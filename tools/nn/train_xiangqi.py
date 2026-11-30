"""Huấn luyện mạng đánh giá nhỏ cho cờ tướng (XiangqiNet, core/src/main/kotlin/.../XiangqiNet.kt).

Dữ liệu: các dòng "fen|điểm tìm kiếm theo Đỏ|kết quả theo Đỏ" do `BenchMainKt nndata xiangqi` sinh ra (workflow nn.yml).
Mục tiêu: sigmoid(ra) ≈ lam * sigmoid(điểm / K) + (1 - lam) * kết quả, tất cả theo góc nhìn bên đi.
Ra: tệp nhị phân đúng định dạng XiangqiNet.read.

Dùng: python train_xiangqi.py <thư mục dữ liệu> <tệp ra .bin> [--hidden 128] [--epochs 30] [--lam 0.7]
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

IN = 1260
L1 = 32
QA = 64.0
K = 400.0
PAD = IN
MAXP = 32
TYPES = {"k": 1, "a": 2, "b": 3, "e": 3, "n": 4, "h": 4, "r": 5, "c": 6, "p": 7}


def feats(board, stm):
    """board: list (ô, quân) với quân = loại | màu<<3. Trả về chỉ số đặc trưng cho góc nhìn bên đi và bên kia."""
    us, them = [], []
    for s, p in board:
        c, t = p >> 3, p & 7
        for persp, out in ((stm, us), (stm ^ 1, them)):
            sq = s if persp == 0 else (9 - s // 9) * 9 + s % 9
            out.append(((0 if c == persp else 1) * 7 + t - 1) * 90 + sq)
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
    result = np.zeros(n, dtype=np.float32)
    i = 0
    seen = set()
    for fn in files:
        with open(fn, encoding="utf-8") as fh:
            for line in fh:
                if i >= n:
                    break
                try:
                    fen, sc, res = line.strip().split("|")
                except ValueError:
                    continue
                if fen in seen:
                    continue
                seen.add(fen)
                board, stm = parse_fen(fen)
                a, b = feats(board, stm)
                us[i, : len(a)] = a
                them[i, : len(b)] = b
                sgn = 1.0 if stm == 0 else -1.0
                score[i] = float(sc) * sgn
                rr = float(res)
                result[i] = rr if stm == 0 else 1.0 - rr
                i += 1
    print(f"đọc {i} thế (khác nhau) từ {len(files)} tệp", flush=True)
    return us[:i], them[:i], score[:i], result[:i]


class Net(nn.Module):
    def __init__(self, h):
        super().__init__()
        self.h = h
        self.ft = nn.Embedding(IN + 1, h, padding_idx=PAD)
        self.ft_bias = nn.Parameter(torch.zeros(h))
        self.l1 = nn.Linear(2 * h, L1)
        self.l2 = nn.Linear(L1, 1)
        nn.init.normal_(self.ft.weight, 0.0, 0.05)
        with torch.no_grad():
            self.ft.weight[PAD].zero_()
            self.ft_bias.fill_(0.3)

    def forward(self, us, them):
        a = self.ft(us).sum(1) + self.ft_bias
        b = self.ft(them).sum(1) + self.ft_bias
        x = torch.clamp(torch.cat([a, b], 1), 0.0, 1.0)
        x = torch.clamp(self.l1(x), 0.0, 1.0)
        return self.l2(x).squeeze(1)


def export(net, path):
    h = net.h
    ft = net.ft.weight.detach()[:IN].numpy()
    ftq = np.clip(np.round(ft * QA), -32767, 32767).astype("<i2")
    fb = np.clip(np.round(net.ft_bias.detach().numpy() * QA), -32767, 32767).astype("<i2")
    w1 = net.l1.weight.detach().numpy().astype("<f4")
    b1 = net.l1.bias.detach().numpy().astype("<f4")
    w2 = net.l2.weight.detach().numpy().reshape(-1).astype("<f4")
    b2 = float(net.l2.bias.detach().numpy()[0])
    with open(path, "wb") as fh:
        fh.write(b"XQN1")
        fh.write(struct.pack("<ii", h, IN))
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
    args = ap.parse_args()
    torch.manual_seed(1)
    torch.set_num_threads(os.cpu_count() or 4)
    t0 = time.time()
    us, them, score, result = load(args.data, args.limit)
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
                net.ft.weight.clamp_(-500.0, 500.0)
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
