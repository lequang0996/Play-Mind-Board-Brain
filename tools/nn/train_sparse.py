"""Huấn luyện mạng đánh giá nhỏ dùng chung (SmallNet, core/src/main/kotlin/.../SmallNet.kt) cho Quoridor và Wall Go.

Dữ liệu: các dòng "chỉ số đặc trưng cách nhau dấu cách|điểm theo bên đi|kết quả theo bên đi" do
`BenchMainKt nndata <game>` sinh ra (workflow nn.yml). Mục tiêu: sigmoid(ra) ≈ lam * sigmoid(điểm / K) + (1 - lam) * kết quả.

Dùng: python train_sparse.py <game> <thư mục dữ liệu> <tệp ra .bin> [--hidden 64] [--epochs 30] [--lam 0.7]
"""
import argparse
import glob
import os
import struct
import sys
import time

import numpy as np
import torch
import torch.nn as nn

INPUTS = {"quoridor": 374, "wallgo": 247}
H2 = 32
K = 400.0


def load(data_dir, inputs, maxf):
    files = sorted(glob.glob(os.path.join(data_dir, "**", "*.txt"), recursive=True))
    rows, sc, res = [], [], []
    seen = set()
    for fn in files:
        with open(fn, encoding="utf-8") as fh:
            for line in fh:
                parts = line.strip().split("|")
                if len(parts) != 3 or parts[0] in seen:
                    continue
                seen.add(parts[0])
                rows.append(parts[0])
                sc.append(float(parts[1]))
                res.append(float(parts[2]))
    n = len(rows)
    idx = np.full((n, maxf), inputs, dtype=np.int16)
    for i, r in enumerate(rows):
        v = [int(x) for x in r.split()][:maxf]
        idx[i, : len(v)] = v
    print(f"đọc {n} thế (khác nhau) từ {len(files)} tệp", flush=True)
    return idx, np.array(sc, dtype=np.float32), np.array(res, dtype=np.float32)


class Net(nn.Module):
    def __init__(self, inputs, h1):
        super().__init__()
        self.inputs, self.h1 = inputs, h1
        self.emb = nn.Embedding(inputs + 1, h1, padding_idx=inputs)
        self.b1 = nn.Parameter(torch.zeros(h1))
        self.l2 = nn.Linear(h1, H2)
        self.l3 = nn.Linear(H2, 1)
        nn.init.normal_(self.emb.weight, 0.0, 0.1)
        with torch.no_grad():
            self.emb.weight[inputs].zero_()
            self.b1.fill_(0.3)

    def forward(self, idx):
        a = torch.clamp(self.emb(idx).sum(1) + self.b1, 0.0, 1.0)
        a = torch.clamp(self.l2(a), 0.0, 1.0)
        return self.l3(a).squeeze(1)


def export(net, path):
    w1 = net.emb.weight.detach()[: net.inputs].numpy().astype("<f4")
    with open(path, "wb") as fh:
        fh.write(b"SMN1")
        fh.write(struct.pack("<iii", net.inputs, net.h1, H2))
        fh.write(w1.tobytes())
        fh.write(net.b1.detach().numpy().astype("<f4").tobytes())
        fh.write(net.l2.weight.detach().numpy().astype("<f4").tobytes())
        fh.write(net.l2.bias.detach().numpy().astype("<f4").tobytes())
        fh.write(net.l3.weight.detach().numpy().reshape(-1).astype("<f4").tobytes())
        fh.write(struct.pack("<ff", float(net.l3.bias.detach().numpy()[0]), K))
    print(f"ghi {path}: {os.path.getsize(path)} byte", flush=True)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("game")
    ap.add_argument("data")
    ap.add_argument("out")
    ap.add_argument("--hidden", type=int, default=64)
    ap.add_argument("--epochs", type=int, default=30)
    ap.add_argument("--lam", type=float, default=0.7)
    ap.add_argument("--batch", type=int, default=8192)
    ap.add_argument("--lr", type=float, default=2e-3)
    ap.add_argument("--min", type=int, default=10000)
    args = ap.parse_args()
    inputs = INPUTS[args.game]
    torch.manual_seed(1)
    torch.set_num_threads(os.cpu_count() or 4)
    t0 = time.time()
    idx, score, result = load(args.data, inputs, 128)
    n = len(score)
    if n < args.min:
        sys.exit("quá ít dữ liệu")
    target = args.lam / (1.0 + np.exp(-score / K)) + (1.0 - args.lam) * result
    perm = np.random.default_rng(1).permutation(n)
    nval = max(1, min(100_000, n // 20))
    val, tr = perm[:nval], perm[nval:]
    idx_t = torch.from_numpy(idx.astype(np.int64))
    tg_t = torch.from_numpy(target.astype(np.float32))
    net = Net(inputs, args.hidden)
    opt = torch.optim.Adam(net.parameters(), lr=args.lr)
    sched = torch.optim.lr_scheduler.CosineAnnealingLR(opt, T_max=args.epochs)

    def loss_on(ix):
        return torch.mean((torch.sigmoid(net(idx_t[ix])) - tg_t[ix]) ** 2)

    for ep in range(args.epochs):
        net.train()
        order = tr[np.random.default_rng(ep).permutation(len(tr))]
        tot = 0.0
        for s in range(0, len(order), args.batch):
            ix = torch.from_numpy(order[s : s + args.batch])
            loss = loss_on(ix)
            opt.zero_grad()
            loss.backward()
            opt.step()
            with torch.no_grad():
                net.emb.weight[inputs].zero_()
            tot += loss.item() * len(ix)
        sched.step()
        net.eval()
        with torch.no_grad():
            vl = loss_on(torch.from_numpy(val)).item()
        print(f"epoch {ep + 1}/{args.epochs} train {tot / len(tr):.5f} val {vl:.5f} ({time.time() - t0:.0f} s)", flush=True)
    export(net, args.out)


if __name__ == "__main__":
    main()
