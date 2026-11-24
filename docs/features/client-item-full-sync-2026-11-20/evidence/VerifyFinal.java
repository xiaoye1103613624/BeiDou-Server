import org.gms.provider.wz.XMLDomMapleData;
import org.gms.provider.Data;
import org.gms.provider.DataTool;
import java.io.FileInputStream;
import java.nio.file.Paths;

/** 最终验证：用服务端真实 XML 解析器读 4 个目标 ID + 号段扩展抽样。 */
public class VerifyFinal {
    static String name(String eqpStr, String cat, String id) {
        try (FileInputStream fis = new FileInputStream(eqpStr)) {
            XMLDomMapleData d = new XMLDomMapleData(fis, Paths.get(eqpStr).getParent());
            return DataTool.getString("Eqp/" + cat + "/" + id + "/name", d, null);
        } catch (Exception e) { return "ERR:" + e; }
    }
    static boolean prop(String base, String cat, String id) {
        String f = base + "/" + cat + "/" + id + ".img.xml";
        try (FileInputStream fis = new FileInputStream(f)) {
            XMLDomMapleData d = new XMLDomMapleData(fis, Paths.get(f).getParent());
            return d.getChildByPath("info") != null;
        } catch (Exception e) { return false; }
    }
    public static void main(String[] args) {
        String zh = "E:/project/BeiDou-Server_s9/gms-server/wz-zh-CN/String.wz/Eqp.img.xml";
        String ch = "E:/project/BeiDou-Server_s9/gms-server/wz/Character.wz";
        String[][] t = {
            {"1072521","Shoes","01072521"}, {"1112422","Ring","01112422"},
            {"1112426","Ring","01112426"}, {"1112429","Ring","01112429"}
        };
        int pass = 0;
        for (String[] x : t) {
            String nm = name(zh, x[1], x[0]);
            boolean p = prop(ch, x[1], x[2]);
            boolean ok = nm != null && !nm.startsWith("ERR") && p;
            if (ok) pass++;
            System.out.println((ok?"PASS":"FAIL") + " id=" + x[0] + " name=" + nm + " prop=" + p);
        }
        // 号段扩展抽样（扩展后 getStringData 应能定位）
        String[][] seg = {{"Cape","1105000"},{"Cape","1108702"},{"Weapon","1212000"},
                          {"Weapon","1242000"},{"Shield","1090000"}};
        for (String[] x : seg) {
            String nm = name(zh, x[0], x[1]);
            System.out.println("SEG " + x[1] + " -> " + (nm != null ? nm : "NO-NAME"));
        }
        System.out.println("TARGET PASS " + pass + "/4");
    }
}
