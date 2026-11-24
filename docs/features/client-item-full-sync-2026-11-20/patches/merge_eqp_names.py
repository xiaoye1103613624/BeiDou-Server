# -*- coding: utf-8 -*-
"""
流式合并完整中文表的 name/desc 节点到 s9 的 Eqp.img.xml（wz-zh-CN + wz 两张）。

结构：Eqp.img > Eqp > 类别 > id > name/desc。
用栈解析，不依赖硬编码缩进层级（BIG 用 2 空格、S9 zh 用 4 空格）。

规则：
- 类别 = 父节点为 "Eqp" 的非数字节点。
- id = 父节点为类别的 6~8 位数字节点，收集其 name/desc。
- 只补 target 中缺失的 id（按去中心化 7 位比对），已存在不覆盖。
- 写前备份 *.bak-namesync-<STAMP>；默认 dry-run，--apply 才写。
"""
import os, re, sys, shutil, argparse

sys.stdout.reconfigure(encoding="utf-8")

BIG = r"E:\project\BeiDou-Server\wz-zh-CN\String.wz\Eqp.img.xml"
S9_TARGETS = [
    r"E:\project\BeiDou-Server_s9\gms-server\wz-zh-CN\String.wz\Eqp.img.xml",
    r"E:\project\BeiDou-Server_s9\gms-server\wz\String.wz\Eqp.img.xml",
]
STAMP = "20261120"

IMGDIR_RE = re.compile(r'<imgdir name="([^"]+)">')
STRING_RE = re.compile(r'<string name="(name|desc)" value="([^"]*)"')


def read_lines(path):
    raw = open(path, "rb").read()
    for enc in ("utf-8", "gbk"):
        try:
            return raw.decode(enc).splitlines(keepends=True), enc
        except UnicodeDecodeError:
            continue
    return raw.decode("utf-8", "replace").splitlines(keepends=True), "utf-8"


def norm_id(s):
    """存在性比对用：去前导 0 的整数字符串。节点名保留原始位数（见 merge 中 node_id）。"""
    return str(int(s)) if s.isdigit() else s


def parse_big(lines):
    """BIG 表固定缩进：Eqp=2, 类别=4, id=6, name/desc=8。按缩进宽度解析，简单可靠。"""
    cats = {}
    cur_cat = None
    cur_id = None
    for line in lines:
        m = re.match(r'^(\s*)<imgdir name="([^"]+)">', line)
        if m:
            ind = len(m.group(1).replace("\t", "    "))
            name = m.group(2)
            if ind == 4 and not name.isdigit():
                cur_cat = name
                cats.setdefault(cur_cat, {})
                cur_id = None
            elif ind == 6 and name.isdigit() and 5 <= len(name) <= 8 and cur_cat:
                # Hair/Face 用 5 位 id（如 30011/20000），其余 6~8 位；统一纳入
                cur_id = name
                cats[cur_cat].setdefault(cur_id, {"name": "", "desc": ""})
            continue
        sm = STRING_RE.search(line)
        if sm and cur_cat and cur_id:
            ind = len(re.match(r'^(\s*)', line).group(1).replace("\t", "    "))
            if ind == 8:
                cats[cur_cat][cur_id][sm.group(1)] = sm.group(2)
    return {c: {i: (v["name"], v["desc"]) for i, v in ids.items() if v["name"]}
            for c, ids in cats.items()}


def merge(target_lines, big_cats):
    existing = set()
    for line in target_lines:
        m = IMGDIR_RE.search(line)
        if m and "<imgdir" in line and m.group(1).isdigit():
            existing.add(norm_id(m.group(1)))

    # 定位每个类别块结束行（同缩进 </imgdir>）
    cat_blocks = {}
    for i, line in enumerate(target_lines):
        m = re.match(r'^(\s*)<imgdir name="([^"]+)">', line)
        if not m:
            continue
        indent, name = m.group(1), m.group(2)
        if name.isdigit() or name in ("Eqp.img", "Eqp"):
            continue
        for j in range(i + 1, len(target_lines)):
            if target_lines[j].strip() == "</imgdir>" and re.match(r'^(\s*)', target_lines[j]).group(1) == indent:
                cat_blocks[name] = (i, j, indent)
                break

    inserts = {}
    added = 0
    for cat, ids in big_cats.items():
        if cat not in cat_blocks:
            continue
        _, end_idx, cat_indent = cat_blocks[cat]
        child = cat_indent + "    "
        grand = child + "    "
        add_lines = []
        for iid, (name, desc) in ids.items():
            if norm_id(iid) in existing:
                continue
            node_id = iid  # 保留 BIG 表原始位数（5/7），与 target 同段一致
            add_lines.append(f'{child}<imgdir name="{node_id}">\n')
            add_lines.append(f'{grand}<string name="name" value="{name}" />\n')
            if desc:
                add_lines.append(f'{grand}<string name="desc" value="{desc}" />\n')
            add_lines.append(f'{child}</imgdir>\n')
            added += 1
        if add_lines:
            inserts[end_idx] = add_lines

    out = list(target_lines)
    for idx in sorted(inserts.keys(), reverse=True):
        out[idx:idx] = inserts[idx]
    return out, added


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--apply", action="store_true")
    args = ap.parse_args()

    big_lines, _ = read_lines(BIG)
    big_cats = parse_big(big_lines)
    print("BIG categories:", {k: len(v) for k, v in sorted(big_cats.items())})

    for tgt in S9_TARGETS:
        if not os.path.exists(tgt):
            print("SKIP (missing):", tgt)
            continue
        lines, enc = read_lines(tgt)
        new_lines, added = merge(lines, big_cats)
        print(f"{'APPLY' if args.apply else 'DRY '} {tgt}: +{added} nodes, enc={enc}")
        if args.apply and added > 0:
            bak = tgt + ".bak-namesync-" + STAMP
            if not os.path.exists(bak):
                shutil.copy2(tgt, bak)
                print("  backup:", bak)
            with open(tgt, "w", encoding=enc, newline="") as f:
                f.writelines(new_lines)
            print("  written, lines", len(lines), "->", len(new_lines))


if __name__ == "__main__":
    main()
