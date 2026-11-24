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
public class WzNullProperty extends WzImageProperty {

    public WzNullProperty(String name, WzObject parent, WzImage wzImage) {
        super(name, WzType.NULL_PROPERTY, parent, wzImage);
    }

    @Override
    public void writeValue(BinaryWriter writer) {
        writer.putByte((byte) 0);
    }

    @Override
    public WzNullProperty deepClone(WzObject parent) {
        return new WzNullProperty(name, parent, null);
    }
}
