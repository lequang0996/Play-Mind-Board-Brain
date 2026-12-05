"""Chấm điểm thế cờ tướng bằng một engine UCI mạnh ("thầy") để huấn luyện XiangqiNet (phương án B, docs/ROADMAP.md).

Đọc các tệp dữ liệu "fen|điểm engine ta theo Đỏ|kết quả theo Đỏ" (BenchMainKt nndata xiangqi) và ghi ra tệp mới với cột 4 =
điểm của engine thầy theo Đỏ (centipawn; chiếu bí -> ±3000). train_xiangqi.py tự đổi cột 4 sang thang điểm của engine ta.
Chỉ chạy trên GitHub Actions (workflow nn.yml); engine thầy không được đưa vào app.

Dùng: python label_uci.py <thư mục vào> <thư mục ra> --engine <tệp chạy> [--evalfile <tệp .nnue>] [--variant xiangqi]
      [--nodes 50000] [--procs 4] [--sample 1.0] [--max-min 300] [--skip <thư mục>]
Mỗi tiến trình con chạy một engine (Threads=1). Quá --max-min phút thì dừng, giữ các thế đã chấm.
--skip: bỏ qua các thế đã có trong tệp đã chấm của một vòng trước (chấm nốt phần còn lại, không chấm lại).
"""
import argparse
import glob
import multiprocessing as mp
import os
import random
import subprocess
import sys
import time
import zlib


class Uci:
    def __init__(self, path, evalfile, variant):
        self.p = subprocess.Popen([path], stdin=subprocess.PIPE, stdout=subprocess.PIPE, text=True, bufsize=1,
                                  cwd=os.path.dirname(os.path.abspath(path)))
        self.send("uci"); self.wait("uciok")
        if variant:
            self.send(f"setoption name UCI_Variant value {variant}")
        if evalfile:
            self.send(f"setoption name EvalFile value {evalfile}")
        self.send("setoption name Threads value 1")
        self.send("setoption name Hash value 32")
        self.send("isready"); self.wait("readyok")

    def send(self, s):
        self.p.stdin.write(s + "\n")

    def wait(self, tok):
        while True:
            line = self.p.stdout.readline()
            if not line:
                raise RuntimeError("engine thoát")
            if line.startswith(tok):
                return line

    def score(self, fen, nodes):
        """Điểm theo bên đi (centipawn), chiếu bí -> ±3000; None nếu engine không báo điểm."""
        self.send(f"position fen {fen} - - 0 1")
        self.send(f"go nodes {nodes}")
        last = None
        while True:
            line = self.p.stdout.readline()
            if not line:
                raise RuntimeError("engine thoát")
            if line.startswith("bestmove"):
                return last
            if line.startswith("info") and " score " in line and " bound" not in line:
                t = line.split()
                i = t.index("score")
                if t[i + 1] == "cp":
                    last = int(t[i + 2])
                elif t[i + 1] == "mate":
                    last = 3000 if int(t[i + 2]) > 0 else -3000

    def close(self):
        try:
            self.send("quit"); self.p.wait(5)
        except Exception:
            self.p.kill()


def work(job):
    fin, fout, a = job
    eng = Uci(a["engine"], a["evalfile"], a["variant"])
    # hạt giống cố định theo tên tệp (hash() của Python đổi mỗi lần chạy)
    rnd = random.Random(zlib.crc32(os.path.basename(fin).encode()))
    seen = set(a["skip"]); n = 0; t_end = a["t_end"]
    with open(fin, encoding="utf-8") as fh, open(fout, "w", encoding="utf-8") as out:
        for line in fh:
            if time.time() > t_end:
                break
            f = line.strip().split("|")
            if len(f) < 3 or f[0] in seen or rnd.random() >= a["sample"]:
                continue
            seen.add(f[0])
            sc = eng.score(f[0], a["nodes"])
            if sc is None:
                continue
            red = sc if f[0].split()[1] == "w" else -sc
            out.write(f"{f[0]}|{f[1]}|{f[2]}|{red}\n")
            n += 1
            if n % 5000 == 0:
                out.flush()
    eng.close()
    return fin, n


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("indir"); ap.add_argument("outdir")
    ap.add_argument("--engine", required=True)
    ap.add_argument("--evalfile", default="")
    ap.add_argument("--variant", default="")
    ap.add_argument("--nodes", type=int, default=50000)
    ap.add_argument("--procs", type=int, default=os.cpu_count() or 4)
    ap.add_argument("--sample", type=float, default=1.0)
    ap.add_argument("--max-min", type=float, default=300)
    ap.add_argument("--skip", default="")
    a = ap.parse_args()
    files = sorted(glob.glob(os.path.join(a.indir, "**", "*.txt"), recursive=True))
    if not files:
        sys.exit("không có tệp dữ liệu")
    os.makedirs(a.outdir, exist_ok=True)
    skip = set()
    if a.skip:
        for f in glob.glob(os.path.join(a.skip, "**", "*.txt"), recursive=True):
            with open(f, encoding="utf-8") as fh:
                skip.update(line.split("|", 1)[0] for line in fh if "|" in line)
        print(f"bỏ qua {len(skip)} thế đã chấm ở vòng trước", flush=True)
    opts = {"skip": skip, "engine": a.engine, "evalfile": a.evalfile, "variant": a.variant, "nodes": a.nodes, "sample": a.sample,
            "t_end": time.time() + a.max_min * 60}
    jobs = [(f, os.path.join(a.outdir, f"lab-{i}-" + os.path.basename(f)), opts) for i, f in enumerate(files)]
    t0 = time.time(); total = 0
    with mp.Pool(min(a.procs, len(jobs))) as pool:
        for fin, n in pool.imap_unordered(work, jobs):
            total += n
            print(f"{os.path.basename(fin)}: {n} thế ({time.time() - t0:.0f} s)", flush=True)
    print(f"Tổng {total} thế đã chấm, {a.nodes} nút mỗi thế, {time.time() - t0:.0f} s", flush=True)


if __name__ == "__main__":
    main()
