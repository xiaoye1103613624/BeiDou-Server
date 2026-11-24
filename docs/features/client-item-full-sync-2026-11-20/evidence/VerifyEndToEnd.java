import org.gms.provider.wz.XMLDomMapleData;
import org.gms.provider.Data;
import org.gms.provider.DataTool;
import java.io.FileInputStream;
import java.nio.file.Paths;

/** 用服务端真实的 XMLDomMapleData 按 getStringData/getItemData 的相同路径验证 4 个 id。 */
public class VerifyEndToEnd {
    static String str(Data d, String path) {
        if (d == null) return null;
        return DataTool.getString(path, d, null);
    }
    public static void main(String[] args) throws Exception {
        // String 表（zh-CN 优先，与 LocalizedDataProvider 一致）
        String eqpStr = "E:/project/BeiDou-Server_s9/gms-server/wz-zh-CN/String.wz/Eqp.img.xml";
        // 属性表
        String charBase = "E:/project/BeiDou-Server_s9/gms-server/wz/Character.wz";

        String[][] targets = {
            {"1072521", "Shoes"}, {"1112422", "Ring"},
            {"1112426", "Ring"}, {"1112429", "Ring"}
        };
        try (FileInputStream fis = new FileInputStream(eqpStr)) {
            XMLDomMapleData eqp = new XMLDomMapleData(fis, Paths.get(eqpStr).getParent());
            for (String[] t : targets) {
                String id = t[0], cat = t[1];
                String name = str(eqp, "Eqp/" + cat + "/" + id + "/name");
                System.out.println("[name] " + id + " -> " + name);
            }
        }
        String[][] props = {
            {"Ring", "01112422"}, {"Ring", "01112426"},
            {"Ring", "01112429"}, {"Shoes", "01072521"}
        };
        for (String[] p : props) {
            String f = charBase + "/" + p[0] + "/" + p[1] + ".img.xml";
            try (FileInputStream fis = new FileInputStream(f)) {
                XMLDomMapleData d = new XMLDomMapleData(fis, Paths.get(f).getParent());
                // 用 getChildByPath 验证节点存在（getItemData 正是这样定位 info 的），
                // 不调用 int 节点的 getData()（会触发 GameConstants 静态链，需 Spring 上下文）。
                boolean info = d.getChildByPath("info") != null;
                boolean slot = d.getChildByPath("info/islot") != null;
                System.out.println("[prop] " + p[1] + " -> info=" + info + " islot=" + slot);
            } catch (Exception e) {
                System.out.println("[prop] " + p[1] + " -> ERROR " + e);
            }
        }
    }
}
