package org.gms.wzparser.properties;

import lombok.Getter;
import lombok.Setter;
import org.gms.wzparser.WzImage;
import org.gms.wzparser.WzImageProperty;
import org.gms.wzparser.WzObject;
import org.gms.wzparser.tools.BinaryWriter;
import org.gms.wzparser.tools.WzType;

@Setter
@Getter
public class WzIntProperty extends WzImageProperty {
    private int value;

    public WzIntProperty(String name, int value, WzObject parent, WzImage wzImage) {
        super(name, WzType.INT_PROPERTY, parent, wzImage);
        this.value = value;
    }

    @Override
    public void writeValue(BinaryWriter writer) {
        writer.putByte((byte) 3);
        writer.writeCompressedInt(value);
    }

    @Override
    public WzIntProperty deepClone(WzObject parent) {
        return new WzIntProperty(name, value, parent, null);
    }
}
