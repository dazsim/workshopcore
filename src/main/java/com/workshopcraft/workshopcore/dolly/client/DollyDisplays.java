package com.workshopcraft.workshopcore.dolly.client;

//? if >=26.1 {
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Vector3f;

/** Display transforms copied from {@code assets/workshopcore/models/item/dolly.json}. */
final class DollyDisplays {
    private DollyDisplays() {
    }

    private static ItemTransform of(float rx, float ry, float rz, float tx, float ty, float tz, float scale) {
        return new ItemTransform(
                new Vector3f(rx, ry, rz),
                new Vector3f(tx * 0.0625F, ty * 0.0625F, tz * 0.0625F),
                new Vector3f(scale, scale, scale));
    }

    static ItemTransform get(ItemDisplayContext context) {
        return switch (context) {
            case THIRD_PERSON_LEFT_HAND, THIRD_PERSON_RIGHT_HAND -> of(120, 180, 0, -2.83F, 10, -4, 0.5F);
            case FIRST_PERSON_LEFT_HAND, FIRST_PERSON_RIGHT_HAND -> of(40, 200, 0, -1.75F, 3.5F, -7.5F, 0.5F);
            case HEAD -> of(100, 0, 180, 0, 0, 0, 1.0F);
            case GUI -> of(28, 21, 0, 0.76F, -3.78F, 0, 0.4F);
            case GROUND -> of(0, 0, 0, 0, 3.4F, 0, 0.2F);
            case FIXED -> of(-7, 180, 0, 0, -2.65F, -5.67F, 0.5F);
            default -> ItemTransform.NO_TRANSFORM;
        };
    }
}
//?} else {
/*final class DollyDisplays {
    private DollyDisplays() {
    }
}*/
//?}
