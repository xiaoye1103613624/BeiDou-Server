package org.gms.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.gms.client.Character;
import org.gms.dao.entity.GiftBagDO;
import org.gms.dao.mapper.GiftBagMapper;
import org.gms.server.CashShop;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;

/**
 * 赞助礼包管理：绑定物品、兑换时间/永久、礼包作为 CDK 与赞助商店的统一奖励源。
 */
@Service
@Slf4j
@AllArgsConstructor
public class GiftBagService {
    private final GiftBagMapper bagMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public List<GiftBagDO> listBags() {
        return bagMapper.selectAll();
    }

    public GiftBagDO saveBag(GiftBagDO bag) {
        if (bag.getId() == null) {
            bag.setCreateTime(new Date());
            bag.setUpdateTime(new Date());
            bagMapper.insert(bag);
        } else {
            bag.setUpdateTime(new Date());
            bagMapper.update(bag);
        }
        return bag;
    }

    public void deleteBag(Long id) {
        bagMapper.deleteById(id);
    }

    public void toggle(Long id) {
        GiftBagDO b = bagMapper.selectOneById(id);
        if (b != null) {
            b.setEnabled(b.getEnabled() != null && b.getEnabled() == 1 ? 0 : 1);
            b.setUpdateTime(new Date());
            bagMapper.update(b);
        }
    }

    /** 校验礼包当前是否可兑换：永久=1；限时=2 且 now 在 [start,end] */
    public void checkExchangeable(Long bagId) {
        GiftBagDO b = bagMapper.selectOneById(bagId);
        if (b == null || b.getEnabled() == null || b.getEnabled() != 1) {
            throw new IllegalArgumentException("礼包不存在或已下架");
        }
        int mode = b.getExchangeMode() == null ? 1 : b.getExchangeMode();
        if (mode == 2) {
            Date now = new Date();
            if (b.getExchangeStart() != null && now.before(b.getExchangeStart())) {
                throw new IllegalArgumentException("礼包兑换尚未开始");
            }
            if (b.getExchangeEnd() != null && now.after(b.getExchangeEnd())) {
                throw new IllegalArgumentException("礼包兑换已过期");
            }
        }
    }

    /** 发放礼包奖励到角色（公共发奖实现，供 CDK/赞助商店/管理员补发复用） */
    public String grantBag(Long bagId, Character chr) {
        GiftBagDO b = bagMapper.selectOneById(bagId);
        if (b == null) throw new IllegalArgumentException("礼包不存在");
        return grantJson(b.getRewardJson(), chr);
    }

    public String grantJson(String json, Character chr) {
        if (json == null || json.isEmpty()) return "空礼包";
        StringBuilder sb = new StringBuilder();
        try {
            JsonNode root = objectMapper.readTree(json);
            int nx = root.path("nx").asInt(0), maple = root.path("maple").asInt(0), meso = root.path("meso").asInt(0);
            if (nx > 0) { chr.getCashShop().gainCash(CashShop.NX_CREDIT, nx); sb.append("点券×").append(nx).append(' '); }
            if (maple > 0) { chr.getCashShop().gainCash(CashShop.MAPLE_POINT, maple); sb.append("抵用×").append(maple).append(' '); }
            if (meso > 0) { chr.gainMeso(meso); sb.append("金币×").append(meso).append(' '); }
            JsonNode items = root.path("items");
            if (items.isArray()) {
                for (JsonNode it : items) {
                    int id = it.path("id").asInt(0);
                    short qty = (short) it.path("qty").asInt(1);
                    long period = it.path("period").asLong(0);
                    if (id <= 0) continue;
                    if (period > 0) org.gms.client.inventory.manipulator.InventoryManipulator.addById(
                            chr.getClient(), id, qty, System.currentTimeMillis() + period * 1000L);
                    else org.gms.client.inventory.manipulator.InventoryManipulator.addById(chr.getClient(), id, qty);
                    sb.append("道具").append(id).append('×').append(qty).append(' ');
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("礼包奖励发放失败：" + e.getMessage(), e);
        }
        log.info("礼包发放 角色={}({}) 结果={}", chr.getId(), chr.getName(), sb);
        return sb.length() == 0 ? "发放完成" : sb.toString();
    }
}
