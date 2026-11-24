package org.gms.wzparser.properties;

import org.gms.wzparser.WzImage;
import org.gms.wzparser.WzImageProperty;
import org.gms.wzparser.WzObject;
import org.gms.wzparser.tools.WzType;

public abstract class WzExtended extends WzImageProperty {
    protected WzExtended(String name, WzType type, WzObject parent, WzImage wzImage) {
        super(name, type, parent, wzImage);
    }
}
