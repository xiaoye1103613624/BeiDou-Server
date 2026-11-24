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
public class WzFloatProperty extends WzImageProperty {
    private float value;

    public WzFloatProperty(String name, float value, WzObject parent, WzImage wzImage) {
        super(name, WzType.FLOAT_PROPERTY, parent, wzImage);
        this.value = value;
    }

    @Override
    public void writeValue(BinaryWriter writer) {
        writer.putByte((byte) 4);
        if (value == 0f) {
            writer.putByte((byte) 0);
        } else {
            writer.putByte((byte) 0x80);
            writer.putFloat(value);
        }
    }

    @Override
    public WzFloatProperty deepClone(WzObject parent) {
        return new WzFloatProperty(name, value, parent, null);
    }
}
