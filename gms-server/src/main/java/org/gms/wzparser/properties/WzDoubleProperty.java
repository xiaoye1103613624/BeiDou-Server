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
public class WzDoubleProperty extends WzImageProperty {
    private double value;

    public WzDoubleProperty(String name, double value, WzObject parent, WzImage wzImage) {
        super(name, WzType.DOUBLE_PROPERTY, parent, wzImage);
        this.value = value;
    }

    @Override
    public void writeValue(BinaryWriter writer) {
        writer.putByte((byte) 5);
        writer.putDouble(value);
    }

    @Override
    public WzDoubleProperty deepClone(WzObject parent) {
        return new WzDoubleProperty(name, value, parent, null);
    }
}
