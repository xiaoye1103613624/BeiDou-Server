# -*- coding: utf-8 -*-
"""
生成「客户端有、服务端无」的全量缺口清单（只读，不写任何 live 文件）。

输出：evidence/gap_manifest.json + evidence/gap_summary.md
口径：
- 客户端装备美术树：E:\\MXD\\BeiDou-Client-xy\\Data\\Character\\<类别>\\<8位id>.img
- 服务端装备属性表：E:\\project\\BeiDou-Server_s9\\gms-server\\wz\\Character.wz\\<类别>\\<8位id>.img.xml
- 客户端道具美术树：Data\\Item\\<类别>\\*.img / 服务端 wz\\Item.wz\\<类别>\\*.img.xml
- 名字覆盖：判断该 id 是否在完整中文表 BeiDou-Server\\wz-zh-CN\\String.wz\\Eqp.img.xml（或其他 String 表）中有 name 节点。
"""
import os, re, json, sys

sys.stdout.reconfigure(encoding="utf-8")

CLIENT_DATA = r"E:\MXD\BeiDou-Client-xy\Data"
SERVER_WZ = r"E:\project\BeiDou-Server_s9\gms-server\wz"
BIG_ZH_EQPF = r"E:\project\BeiDou-Server\wz-zh-CN\String.wz\Eqp.img.xml"
OUT_DIR = r"E:\project\BeiDou-Server_s9\docs\features\client-item-full-sync-2026-11-20\evidence"


def read_ids_from_strings(path):
    try:
        txt = open(path, encoding="utf-8").read()
    except UnicodeDecodeError:
        txt = open(path, encoding="gbk", errors="replace").read()
    # 8位文件名 -> 7位 id（去掉前导 0），名字表用 7 位节点名
    return set(re.findall(r'<imgdir name="(\d{6,8})">', txt))


def collect_gap(client_root, server_root, named_ids):
    """返回 {类别: {"missing":[...], "named":[...]}}，基于文件名 stem 比对。"""
    result = {}
    cats = sorted(
        set([d for d in os.listdir(client_root) if os.path.isdir(os.path.join(client_root, d))])
    )
    for cat in cats:
        cp = os.path.join(client_root, cat)
        sp = os.path.join(server_root, cat)
        cf = [f for f in os.listdir(cp) if f.lower().endswith(".img")]
        sf = set()
        if os.path.isdir(sp):
            sf = set(f[:-8] for f in os.listdir(sp) if f.lower().endswith(".img.xml"))
        missing = []
        for f in cf:
            stem = f[:-4]  # 去 .img
            if stem in sf:
                continue
            item_id = str(int(stem)) if stem.isdigit() else stem
            missing.append({"file": stem, "itemId": item_id, "hasName": item_id in named_ids})
        if missing:
            result[cat] = {
                "clientCount": len(cf),
                "serverCount": len(sf),
                "missingCount": len(missing),
                "namedCount": sum(1 for x in missing if x["hasName"]),
                "missing": missing,
            }
    return result


def main():
    named = read_ids_from_strings(BIG_ZH_EQPF)
    print("big zh table id nodes:", len(named))

    char_gap = collect_gap(os.path.join(CLIENT_DATA, "Character"),
                           os.path.join(SERVER_WZ, "Character.wz"), named)
    item_gap = collect_gap(os.path.join(CLIENT_DATA, "Item"),
                           os.path.join(SERVER_WZ, "Item.wz"), named)

    manifest = {
        "generatedAt": "2026-11-20",
        "clientData": CLIENT_DATA,
        "serverWz": SERVER_WZ,
        "nameSource": BIG_ZH_EQPF,
        "nameSourceIdCount": len(named),
        "character": char_gap,
        "item": item_gap,
        "total": {
            "missing": sum(v["missingCount"] for v in char_gap.values()) +
                       sum(v["missingCount"] for v in item_gap.values()),
            "named": sum(v["namedCount"] for v in char_gap.values()) +
                     sum(v["namedCount"] for v in item_gap.values()),
        },
    }
    os.makedirs(OUT_DIR, exist_ok=True)
    with open(os.path.join(OUT_DIR, "gap_manifest.json"), "w", encoding="utf-8") as f:
        json.dump(manifest, f, ensure_ascii=False, indent=2)

    lines = ["# 客户端有 / 服务端无 缺口清单（2026-11-20）", "",
             f"名字源：{BIG_ZH_EQPF}，共 {len(named)} 个 id 节点。", "",
             "## 汇总", "",
             f"- 总缺失 img：{manifest['total']['missing']}",
             f"- 其中在完整中文表中有 name：{manifest['total']['named']} "
             f"({manifest['total']['named']*100//max(1,manifest['total']['missing'])}%)", "",
             "## Character", "", "| 类别 | 客户端 | 服务端 | 缺失 | 有名字 |", "|---|---|---|---|---|"]
    for cat, v in sorted(char_gap.items(), key=lambda x: -x[1]["missingCount"]):
        lines.append(f"| {cat} | {v['clientCount']} | {v['serverCount']} | {v['missingCount']} | {v['namedCount']} |")
    lines += ["", "## Item", "", "| 类别 | 客户端 | 服务端 | 缺失 | 有名字 |", "|---|---|---|---|---|"]
    for cat, v in sorted(item_gap.items(), key=lambda x: -x[1]["missingCount"]):
        lines.append(f"| {cat} | {v['clientCount']} | {v['serverCount']} | {v['missingCount']} | {v['namedCount']} |")
    with open(os.path.join(OUT_DIR, "gap_summary.md"), "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")

    print("total missing:", manifest["total"]["missing"], "named:", manifest["total"]["named"])
    print("manifest written to", OUT_DIR)


if __name__ == "__main__":
    main()
