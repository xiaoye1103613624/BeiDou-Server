package org.gms.wzparser.properties;

import lombok.Getter;
import lombok.Setter;
import org.gms.wzparser.WzImage;
import org.gms.wzparser.WzObject;
import org.gms.wzparser.tools.BinaryWriter;
import org.gms.wzparser.tools.WzType;

@Setter
@Getter
public class WzVectorProperty extends WzExtended {
    private int x;
    private int y;

    public WzVectorProperty(String name, int x, int y, WzObject parent, WzImage wzImage) {
        super(name, WzType.VECTOR_PROPERTY, parent, wzImage);
        this.x = x;
        this.y = y;
    }

    @Override
    public void writeValue(BinaryWriter writer) {
        writer.writeStringBlock(WzExtendedType.VECTOR.getString(), WzImage.withoutOffsetFlag, WzImage.withOffsetFlag);
        writer.writeCompressedInt(x);
        writer.writeCompressedInt(y);
    }

    @Override
    public WzVectorProperty deepClone(WzObject parent) {
        return new WzVectorProperty(name, x, y, parent, null);
    }
}
