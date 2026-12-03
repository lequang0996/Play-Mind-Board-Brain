"""Huấn luyện mạng đánh giá nhỏ cho cờ tướng (XiangqiNet, core/src/main/kotlin/.../XiangqiNet.kt).

Dữ liệu: các dòng "fen|điểm tìm kiếm theo Đỏ|kết quả theo Đỏ[|điểm Pikafish theo Đỏ]" do `BenchMainKt nndata xiangqi`
sinh ra (workflow nn.yml); cột 4 do tools/nn/label_pikafish.py thêm vào (Pikafish chấm điểm thế cờ, sâu hơn nhiều so với
engine của ta). Có cột 4 thì dùng điểm Pikafish, đổi sang thang điểm của engine bằng hệ số khớp trên các thế có cả hai điểm
(để các ngưỡng tìm kiếm của engine vẫn đúng).
Mục tiêu: sigmoid(ra) ≈ lam * sigmoid(điểm / K) + (1 - lam) * kết quả, tất cả theo góc nhìn bên đi.
Đặc trưng: --buckets 9 chia theo ô tướng mình (kiểu HalfKP); huấn luyện "phân rã": thêm một bảng chung 1260 đặc trưng cộng
vào mọi nhóm (nhóm ít dữ liệu vẫn học được), khi xuất thì gộp vào từng nhóm.
Ra: tệp nhị phân đúng định dạng XiangqiNet.read ("XQN2" khi buckets = 9, "XQN1" khi buckets = 1).

Dùng: python train_xiangqi.py <thư mục dữ liệu> <tệp ra .bin> [--hidden 64] [--epochs 20] [--lam 0.7] [--buckets 9] [--label auto|own|pika]
"""
import argparse
import glob
import math
import os
import struct
import sys
import time

import numpy as np
import torch
import torch.nn as nn

IN = 1260          # đặc trưng của một nhóm (quân × ô)
L1 = 32
QA = 64.0
K = 400.0
MAXP = 32
NB = 9             # đặt lại theo --buckets trong main()
PAD = NB * IN
TYPES = {"k": 1, "a": 2, "b": 3, "e": 3, "n": 4, "h": 4, "r": 5, "c": 6, "p": 7}


def king_bucket(persp, ksq):
    """Giống XiangqiNet.kingBucket: ô tướng theo góc nhìn persp -> 0..8."""
    r0, f = ksq // 9, ksq % 9
    r = r0 if persp == 0 else 9 - r0
    return min(max(r, 0), 2) * 3 + min(max(f - 3, 0), 2)


def feats(board, stm):
    """board: list (ô, quân) với quân = loại | màu<<3. Trả về chỉ số đặc trưng cho góc nhìn bên đi và bên kia."""
    ks = [4, 85]
    for s, p in board:
        if p & 7 == 1:
            ks[p >> 3] = s
    us, them = [], []
    for persp, out in ((stm, us), (stm ^ 1, them)):
        kb = king_bucket(persp, ks[persp]) if NB > 1 else 0
        for s, p in board:
            c, t = p >> 3, p & 7
            sq = s if persp == 0 else (9 - s // 9) * 9 + s % 9
            out.append(kb * IN + ((0 if c == persp else 1) * 7 + t - 1) * 90 + sq)
    return us, them


def parse_fen(fen):
    parts = fen.split()
    board = []
    r, f = 9, 0
    for ch in parts[0]:
        if ch == "/":
            r -= 1
            f = 0
        elif ch.isdigit():
            f += int(ch)
        else:
            board.append((r * 9 + f, TYPES[ch.lower()] | (0 if ch.isupper() else 8)))
            f += 1
    stm = 1 if len(parts) > 1 and parts[1] == "b" else 0
    return board, stm


def load(data_dir, limit):
    files = sorted(glob.glob(os.path.join(data_dir, "**", "*.txt"), recursive=True))
    n = 0
    for fn in files:
        with open(fn, encoding="utf-8") as fh:
            for _ in fh:
                n += 1
    n = min(n, limit)
    us = np.full((n, MAXP), PAD, dtype=np.int16)
    them = np.full((n, MAXP), PAD, dtype=np.int16)
    score = np.zeros(n, dtype=np.float32)
    pika = np.full(n, np.nan, dtype=np.float32)
    result = np.zeros(n, dtype=np.float32)
    i = 0
    seen = set()
    for fn in files:
        with open(fn, encoding="utf-8") as fh:
            for line in fh:
                if i >= n:
                    break
                f = line.strip().split("|")
                if len(f) < 3:
                    continue
                fen, sc, res = f[0], f[1], f[2]
                if fen in seen:
                    continue
                seen.add(fen)
                board, stm = parse_fen(fen)
                a, b = feats(board, stm)
                us[i, : len(a)] = a
                them[i, : len(b)] = b
                sgn = 1.0 if stm == 0 else -1.0
                score[i] = float(sc) * sgn
                if len(f) >= 4 and f[3] != "":
                    pika[i] = float(f[3]) * sgn
                rr = float(res)
                result[i] = rr if stm == 0 else 1.0 - rr
                i += 1
    print(f"đọc {i} thế (khác nhau) từ {len(files)} tệp; có điểm Pikafish: {int(np.sum(~np.isnan(pika[:i])))}", flush=True)
    return us[:i], them[:i], score[:i], pika[:i], result[:i]


def merge_labels(score, pika, mode):
    """Điểm dùng để huấn luyện (theo bên đi, thang điểm của engine)."""
    has = ~np.isnan(pika)
    if mode == "own" or not has.any():
        return score
    m = has & (np.abs(score) > 30) & (np.abs(score) < 1500) & (np.abs(pika) > 30) & (np.abs(pika) < 1500)
    a = float(np.sum(score[m] * pika[m]) / max(np.sum(pika[m] ** 2), 1e-9)) if m.sum() > 1000 else 1.0
    corr = float(np.corrcoef(score[m], pika[m])[0, 1]) if m.sum() > 1000 else float("nan")
    print(f"thang điểm: điểm engine ≈ {a:.3f} × điểm Pikafish (tương quan {corr:.3f}, {int(m.sum())} thế)", flush=True)
    out = np.where(has, np.clip(pika * a, -3000, 3000), score).astype(np.float32)
    if mode == "pika":
        out[~has] = np.nan
    return out


class Net(nn.Module):
    def __init__(self, h):
        super().__init__()
        self.h = h
        self.ft = nn.Embedding(PAD + 1, h, padding_idx=PAD)
        # bảng chung (phân rã): cộng vào mọi nhóm, gộp lại khi xuất; nb = 1 thì không cần
        self.fb = nn.Embedding(IN + 1, h, padding_idx=IN) if NB > 1 else None
        self.ft_bias = nn.Parameter(torch.zeros(h))
        self.l1 = nn.Linear(2 * h, L1)
        self.l2 = nn.Linear(L1, 1)
        nn.init.normal_(self.ft.weight, 0.0, 0.05 if NB == 1 else 0.01)
        with torch.no_grad():
            self.ft.weight[PAD].zero_()
            self.ft_bias.fill_(0.3)
            if self.fb is not None:
                nn.init.normal_(self.fb.weight, 0.0, 0.05)
                self.fb.weight[IN].zero_()

    def side(self, idx):
        a = self.ft(idx).sum(1) + self.ft_bias
        if self.fb is not None:
            base = torch.where(idx == PAD, torch.full_like(idx, IN), idx % IN)
            a = a + self.fb(base).sum(1)
        return a

    def forward(self, us, them):
        a = self.side(us)
        b = self.side(them)
        x = torch.clamp(torch.cat([a, b], 1), 0.0, 1.0)
        x = torch.clamp(self.l1(x), 0.0, 1.0)
        return self.l2(x).squeeze(1)


def export(net, path):
    h = net.h
    ft = net.ft.weight.detach()[:PAD].numpy().copy()
    if net.fb is not None:
        fb_ = net.fb.weight.detach()[:IN].numpy()
        for kb in range(NB):
            ft[kb * IN:(kb + 1) * IN] += fb_
    ftq = np.clip(np.round(ft * QA), -32767, 32767).astype("<i2")
    fb = np.clip(np.round(net.ft_bias.detach().numpy() * QA), -32767, 32767).astype("<i2")
    w1 = net.l1.weight.detach().numpy().astype("<f4")
    b1 = net.l1.bias.detach().numpy().astype("<f4")
    w2 = net.l2.weight.detach().numpy().reshape(-1).astype("<f4")
    b2 = float(net.l2.bias.detach().numpy()[0])
    with open(path, "wb") as fh:
        if NB == 1:
            fh.write(b"XQN1")
            fh.write(struct.pack("<ii", h, IN))
        else:
            fh.write(b"XQN2")
            fh.write(struct.pack("<iii", h, NB * IN, NB))
        fh.write(ftq.tobytes())
        fh.write(fb.tobytes())
        fh.write(w1.tobytes())
        fh.write(b1.tobytes())
        fh.write(w2.tobytes())
        fh.write(struct.pack("<ff", b2, K))
    print(f"ghi {path}: {os.path.getsize(path)} byte", flush=True)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("data")
    ap.add_argument("out")
    ap.add_argument("--hidden", type=int, default=128)
    ap.add_argument("--epochs", type=int, default=30)
    ap.add_argument("--lam", type=float, default=0.7)
    ap.add_argument("--batch", type=int, default=16384)
    ap.add_argument("--lr", type=float, default=2e-3)
    ap.add_argument("--limit", type=int, default=40_000_000)
    ap.add_argument("--min", type=int, default=10000)
    ap.add_argument("--buckets", type=int, default=9, choices=[1, 9])
    ap.add_argument("--label", default="auto", choices=["auto", "own", "pika"])
    args = ap.parse_args()
    global NB, PAD
    NB = args.buckets
    PAD = NB * IN
    torch.manual_seed(1)
    torch.set_num_threads(os.cpu_count() or 4)
    t0 = time.time()
    us, them, score, pika, result = load(args.data, args.limit)
    score = merge_labels(score, pika, args.label)
    keep = ~np.isnan(score)
    if not keep.all():
        us, them, score, result = us[keep], them[keep], score[keep], result[keep]
    del pika
    n = len(score)
    if n < args.min:
        sys.exit("quá ít dữ liệu")
    target = args.lam / (1.0 + np.exp(-score / K)) + (1.0 - args.lam) * result
    perm = np.random.default_rng(1).permutation(n)
    nval = min(200_000, n // 20)
    val, tr = perm[:nval], perm[nval:]
    # Giữ chỉ số int16 trong bộ nhớ, đổi sang int64 theo từng lô (đổi cả mảng một lần tốn 16 GB với ~30 triệu thế).
    tg = target.astype(np.float32)
    del score, result, target
    net = Net(args.hidden)
    opt = torch.optim.Adam(net.parameters(), lr=args.lr)
    sched = torch.optim.lr_scheduler.CosineAnnealingLR(opt, T_max=args.epochs)

    def loss_on(idx):
        out = net(torch.from_numpy(us[idx].astype(np.int64)), torch.from_numpy(them[idx].astype(np.int64)))
        return torch.mean((torch.sigmoid(out) - torch.from_numpy(tg[idx])) ** 2)

    for ep in range(args.epochs):
        net.train()
        rng = np.random.default_rng(ep)
        order = tr[rng.permutation(len(tr))]
        tot, cnt = 0.0, 0
        for s in range(0, len(order), args.batch):
            idx = order[s : s + args.batch]
            loss = loss_on(idx)
            opt.zero_grad()
            loss.backward()
            opt.step()
            with torch.no_grad():
                net.ft.weight[PAD].zero_()
                net.ft.weight.clamp_(-250.0, 250.0)
                if net.fb is not None:
                    net.fb.weight[IN].zero_()
                    net.fb.weight.clamp_(-250.0, 250.0)
            tot += loss.item() * len(idx)
            cnt += len(idx)
        sched.step()
        net.eval()
        with torch.no_grad():
            vl = sum(loss_on(val[s : s + 65536]).item() * len(val[s : s + 65536])
                     for s in range(0, nval, 65536)) / nval
        print(f"epoch {ep + 1}/{args.epochs} train {tot / cnt:.5f} val {vl:.5f} ({time.time() - t0:.0f} s)", flush=True)
    export(net, args.out)


if __name__ == "__main__":
    main()
