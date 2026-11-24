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
public class WzLongProperty extends WzImageProperty {
    private long value;

    public WzLongProperty(String name, long value, WzObject parent, WzImage wzImage) {
        super(name, WzType.LONG_PROPERTY, parent, wzImage);
        this.value = value;
    }

    @Override
    public void writeValue(BinaryWriter writer) {
        writer.putByte((byte) 20);
        writer.writeCompressedLong(value);
    }

    @Override
    public WzLongProperty deepClone(WzObject parent) {
        return new WzLongProperty(name, value, parent, null);
    }
}
