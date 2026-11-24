# -*- coding: utf-8 -*-
"""
从客户端加密 img 用 orange-wz MCP 批量提取 info 数值属性，导出为 s9 服务端 XML。

- 只处理「客户端有、s9 无」的装备 img（剩余 18,067 个）。
- 分批 load_files + query_nodes（info 节点，maxDepth=1），每批 200。
- 转换规则：只保留服务端 getEquipStats 关心的标量字段（islot/vslot/cash/req*/inc*/tuc 等），
  canvas/uol/vector/imgdir（图片帧）不写入——服务端不解析它们，客户端用自身 img 显示。
- 输出 <cat>/<id>.img.xml 到 s9 Character.wz（--apply 才写）。

注意：跨端 img 不做「解密后原样落盘」，而是「解析属性→重建服务端 XML」，
因此不涉及 AGENTS.md §3.1 的跨端转 key 门禁（那针对直接复制/粘贴加密 img）。
"""
import os, sys, json, re, argparse, urllib.request, time

sys.stdout.reconfigure(encoding="utf-8")

MCP_URL = "http://127.0.0.1:10012/mcp"
KEY = {"name": "GMS", "ivBase64": "TSPHKw==",
       "userKeyBase64": open(r"E:\project\MapleStory-Client\tools\_gms_key_128.b64").read().strip()}
CLIENT_DATA = r"E:\MXD\BeiDou-Client-xy\Data\Character"
S9_CHAR = r"E:\project\BeiDou-Server_s9\gms-server\wz\Character.wz"
BATCH = 50

# 服务端 XML info 里的标量字段（保留这些；其余图片/帧字段丢弃）
KEEP_SCALARS = {"islot", "vslot", "cash", "tuc", "reqJob", "reqLevel", "reqSTR", "reqDEX",
                "reqINT", "reqLUK", "reqPOP", "incSTR", "incDEX", "incINT", "incLUK",
                "incPAD", "incMAD", "incPDD", "incMDD", "incMHP", "incMMP", "incACC",
                "incEVA", "incSpeed", "incJump", "price", "notSale", "tradeBlock",
                "accountSharable", "sharableOnce", "only", "setItemID", "extendFrame",
                # Item 道具类字段
                "life", "hungry", "nameTag", "chatBalloon", "pickupItem", "multiPet",
                "autoBuff", "slotMax", "timeLimited", "success", "type", "mob", "path",
                "rate", "z", "wonderGrade", "noRevive", "longRange", "consumeHP",
                "sweepForDrop", "recoveryHP", "maxExp", "expRate", "cashExpTicketOn",
                "partyExpOn", "dropBlock", "notExtend", "tradeAvailable", "useTradeBlock"}


_RPC_ID = [0]


def rpc(method, params, sid=None, timeout=180):
    h = {"Accept": "application/json, text/event-stream", "Content-Type": "application/json"}
    if sid:
        h["Mcp-Session-Id"] = sid
    _RPC_ID[0] += 1
    req = urllib.request.Request(MCP_URL, data=json.dumps(
        {"jsonrpc": "2.0", "id": _RPC_ID[0], "method": method, "params": params}).encode(), headers=h)
    r = urllib.request.urlopen(req, timeout=timeout)
    body = r.read().decode("utf-8", "replace")
    return r.headers.get("mcp-session-id"), parse(body)


def parse(body):
    body = body.strip()
    if body.startswith("{"):
        return json.loads(body)
    for line in body.splitlines():
        if line.startswith("data:") and line[5:].strip().startswith("{"):
            return json.loads(line[5:].strip())
    return None


def init():
    sid, _ = rpc("initialize", {"protocolVersion": "2025-03-26", "capabilities": {},
                                "clientInfo": {"name": "sync", "version": "1"}})
    rpc("notifications/initialized", {}, sid)
    return sid


def call_tool(sid, name, args):
    _, resp = rpc("tools/call", {"name": name, "arguments": args}, sid)
    return (resp or {}).get("result", {}).get("structuredContent")


args_global = "Character"


def info_to_xml(stem, info_tree):
    """从 info 节点树提取标量属性，生成服务端 XML info 块。返回 None 表示无有效属性。"""
    children = (info_tree or {}).get("children", [])
    fields = []
    for ch in children:
        nm = ch.get("name")
        if nm not in KEEP_SCALARS:
            continue
        typ = ch.get("type", "")
        val = ch.get("value")
        if val is None:
            continue
        if "STRING" in typ:
            fields.append(f'    <string name="{nm}" value="{val}"/>')
        elif "INT" in typ or "SHORT" in typ or "LONG" in typ:
            fields.append(f'    <int name="{nm}" value="{int(val)}"/>')
        elif "FLOAT" in typ or "DOUBLE" in typ:
            fields.append(f'    <int name="{nm}" value="{int(float(val))}"/>')
    if not fields:
        return None
    if args_global == "Character" and not any("islot" in x for x in fields):
        # 装备至少要有 islot 才可穿戴；Item 道具不要求
        return None
    xml = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>\n'
    xml += f'<imgdir name="{stem}.img">\n  <imgdir name="info">\n'
    xml += "\n".join(fields) + "\n"
    xml += "  </imgdir>\n</imgdir>\n"
    return xml


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--apply", action="store_true")
    ap.add_argument("--limit", type=int, default=0, help="0=全部；>0只处理前N个（POC）")
    ap.add_argument("--root", choices=["Character", "Item"], default="Character")
    args = ap.parse_args()

    global CLIENT_DATA, S9_CHAR, args_global
    args_global = args.root
    if args.root == "Item":
        CLIENT_DATA = r"E:\MXD\BeiDou-Client-xy\Data\Item"
        S9_CHAR = r"E:\project\BeiDou-Server_s9\gms-server\wz\Item.wz"

    # 收集剩余缺失
    todo = []
    for cat in os.listdir(CLIENT_DATA):
        cp = os.path.join(CLIENT_DATA, cat)
        if not os.path.isdir(cp):
            continue
        sp = os.path.join(S9_CHAR, cat)
        have = set(f[:-8] for f in os.listdir(sp) if f.endswith(".img.xml")) if os.path.isdir(sp) else set()
        for f in os.listdir(cp):
            if f.endswith(".img") and f[:-4] not in have:
                todo.append((cat, f[:-4], os.path.join(cp, f)))
    if args.limit:
        todo = todo[:args.limit]
    print("todo:", len(todo))

    sid = init()
    exported = noinfo = 0
    t0 = time.time()
    for bi in range(0, len(todo), BATCH):
        chunk = todo[bi:bi + BATCH]
        call_tool(sid, "load_files", {"paths": [x[2] for x in chunk], "key": KEY, "exclusive": False})
        queries = [{"rootPath": x[2], "nodePath": "info", "op": "tree",
                    "maxDepth": 1, "autoParse": True, "includePng": False} for x in chunk]
        res = call_tool(sid, "query_nodes", {"queries": queries}) or {}
        results = res.get("results", [])
        # 个别 img 解析失败会让整批 isError → 回退逐个查询，跳过坏文件
        if not results:
            by_path = {}
            for q in queries:
                one = call_tool(sid, "query_nodes", {"queries": [q]}) or {}
                rs = one.get("results", [])
                if rs and (rs[0] or {}).get("tree"):
                    by_path[q["rootPath"]] = rs[0]["tree"]
            results = [{"tree": by_path.get(x[2])} for x in chunk]
        else:
            # 用 rootPath 建映射，避免顺序/缺失错配
            by_path = {}
            for rr in results:
                t = (rr or {}).get("tree") or {}
                if t.get("rootPath"):
                    by_path[t["rootPath"]] = t
        hit = sum(1 for x in chunk if x[2] in by_path)
        if hit != len(chunk):
            print(f"    [WARN] batch {bi//BATCH+1}: results={len(results)} by_path_hit={hit}/{len(chunk)}")
        for (cat, stem, path), _ in zip(chunk, queries):
            tree = by_path.get(path)
            xml = info_to_xml(stem, tree)
            if xml is None:
                noinfo += 1
                continue
            if args.apply:
                d = os.path.join(S9_CHAR, cat)
                os.makedirs(d, exist_ok=True)
                with open(os.path.join(d, stem + ".img.xml"), "w", encoding="utf-8", newline="") as f:
                    f.write(xml)
            exported += 1
        call_tool(sid, "unload_all", {})
        print(f"  batch {bi//BATCH+1}: {min(bi+BATCH,len(todo))}/{len(todo)} exported={exported} noinfo={noinfo} {time.time()-t0:.1f}s")
    print(f"DONE exported={exported} noinfo={noinfo} time={time.time()-t0:.1f}s")


if __name__ == "__main__":
    main()
