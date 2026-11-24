import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import java.io.File;

/** 校验合并后的 Eqp.img.xml 可被标准 DOM 解析，且 4 个目标 ID 的 name 存在。 */
public class VerifyEqpXml {
    static String findName(Document doc, String id) {
        NodeList all = doc.getElementsByTagName("imgdir");
        for (int i = 0; i < all.getLength(); i++) {
            Element e = (Element) all.item(i);
            if (id.equals(e.getAttribute("name"))) {
                NodeList ch = e.getElementsByTagName("string");
                for (int j = 0; j < ch.getLength(); j++) {
                    Element s = (Element) ch.item(j);
                    if ("name".equals(s.getAttribute("name"))) return s.getAttribute("value");
                }
            }
        }
        return null;
    }
    public static void main(String[] args) throws Exception {
        String[] files = {
            "E:/project/BeiDou-Server_s9/gms-server/wz-zh-CN/String.wz/Eqp.img.xml",
            "E:/project/BeiDou-Server_s9/gms-server/wz/String.wz/Eqp.img.xml"
        };
        String[] ids = {"1072521", "1112422", "1112426", "1112429"};
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        DocumentBuilder b = f.newDocumentBuilder();
        for (String file : files) {
            Document doc = b.parse(new File(file));
            System.out.println("OK parse: " + file);
            for (String id : ids) {
                System.out.println("  " + id + " = " + findName(doc, id));
            }
        }
    }
}
