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
public class WzShortProperty extends WzImageProperty {
    private short value;

    public WzShortProperty(String name, short value, WzObject parent, WzImage wzImage) {
        super(name, WzType.SHORT_PROPERTY, parent, wzImage);
        this.value = value;
    }

    @Override
    public void writeValue(BinaryWriter writer) {
        writer.putByte((byte) 2);
        writer.putShort(value);
    }

    @Override
    public WzShortProperty deepClone(WzObject parent) {
        return new WzShortProperty(name, value, parent, null);
    }
}
