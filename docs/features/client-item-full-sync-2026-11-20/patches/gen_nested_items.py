# -*- coding: utf-8 -*-
"""递归扫描 Item.nx，找出所有含 info 的叶子道具 ID（含嵌套目录如 0526/05260000），
与服务端 Item.wz 比对，补齐缺失的属性 XML。排除备份/临时文件。
"""
import os, sys, xml.etree.ElementTree as ET
sys.stdout.reconfigure(encoding="utf-8")
sys.path.insert(0, r"E:\project\MapleStory-Client\tools")
from nx_inspect import Nx

NX = r"E:\MXD\BeiDou-Client-xy\Data\.nxcache\Item.nx"
S9 = r"E:\project\BeiDou-Server_s9\gms-server\wz\Item.wz"
CATS = ["Cash", "Consume", "Etc", "Install", "Pet", "Special"]


def esc(v):
    return (str(v).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace('"', "&quot;"))


def clean(v):
    return v.strip().strip("'") if isinstance(v, str) else str(v)


def node_to_xml(iid, info, nx):
    lines = ['<?xml version="1.0" encoding="UTF-8" standalone="yes"?>',
             f'<imgdir name="{iid}.img">', '  <imgdir name="info">']
    for ch in nx.children(info):
        n = nx.name(ch)
        _,_,_,ntype,data,w,h = nx.node(ch)
        try:
            val = clean(nx.value(ch))
        except Exception:
            continue  # 跳过损坏/越界的 real 等节点
        if ntype == 1:
            lines.append(f'    <int name="{esc(n)}" value="{esc(val)}"/>')
        elif ntype == 2:
            try: lines.append(f'    <int name="{esc(n)}" value="{int(float(val))}"/>')
            except ValueError: pass
        elif ntype == 3:
            lines.append(f'    <string name="{esc(n)}" value="{esc(val)}"/>')
        elif ntype == 4:
            v = val.strip("()").split(",")
            if len(v) == 2:
                lines.append(f'    <vector name="{esc(n)}" x="{esc(v[0].strip())}" y="{esc(v[1].strip())}"/>')
    lines += ['  </imgdir>', '</imgdir>']
    return "\r\n".join(lines) + "\r\n"


def main():
    nx = Nx(NX)
    gen = 0
    for cat in CATS:
        root = nx.find(cat)
        if root is None: continue
        d = os.path.join(S9, cat)
        have = set(f[:-8] for f in os.listdir(d) if f.endswith(".img.xml")) if os.path.isdir(d) else set()
        # 递归所有层级，收集「名字为纯数字且含 info 子节点」的节点
        stack = [root]
        found = []
        while stack:
            n = stack.pop()
            for c in nx.children(n):
                cn = nx.name(c)
                kids = nx.children(c)
                names = [nx.name(k) for k in kids]
                if cn.replace(".img", "").isdigit() and "info" in names:
                    iid = cn[:-4] if cn.endswith(".img") else cn
                    info = next((k for k in kids if nx.name(k) == "info"), None)
                    found.append((iid, info))
                stack.append(c)
        missing = [(i, info) for i, info in found if i not in have]
        for iid, info in missing:
            xml = node_to_xml(iid, info, nx)
            try: ET.fromstring(xml)
            except ET.ParseError: continue
            os.makedirs(d, exist_ok=True)
            with open(os.path.join(d, iid + ".img.xml"), "w", encoding="utf-8", newline="") as f:
                f.write(xml)
            gen += 1
        print(f"{cat:10s} leaf-items={len(found)} missing_was={len(missing)} generated={len(missing)}")
    print("TOTAL generated:", gen)


if __name__ == "__main__": main()
