package hook.phone;

import net.minecraft.class_10055;
import net.minecraft.class_11659;
import net.minecraft.class_12249;
import net.minecraft.class_1297;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_3883;
import net.minecraft.class_3887;
import net.minecraft.class_4587;
import net.minecraft.class_4588;
import net.minecraft.class_4608;
import net.minecraft.class_591;

/** Draws the Hook Phone in the left hand of players who have theirs out (you in third person, other HookVisuals users). */
public final class PhoneFeatureRenderer extends class_3887<class_10055, class_591> {
    private static final class_2960 TEX = class_2960.method_60655("hook", "textures/phone/phone_model.png");

    public PhoneFeatureRenderer(class_3883<class_10055, class_591> context) {
        super(context);
    }

    /** Whether the entity with this id holds a phone right now. */
    public static boolean holding(int entityId) {
        class_310 mc = class_310.method_1551();
        if (mc.field_1687 == null) return false;
        class_1297 e = mc.field_1687.method_8469(entityId);
        if (e == null) return false;
        // the selfie camera is the phone itself: it is not in the picture
        if (e == mc.field_1724) return PhoneScreen.current != null && PhoneScreen.selfieDistance() <= 0f;
        return PhoneModule.active() && PhoneModule.showOthers() && PhoneNet.heldBy.contains(e.method_5667());
    }

    @Override
    public void method_4199(class_4587 m, class_11659 commands, int light, class_10055 state, float animationProgress, float headYaw) {
        if (!holding(state.field_53528)) return;
        class_591 model = (class_591) this.method_17165();
        m.method_22903();
        model.field_27433.method_22703(m);
        // in the fist at the end of the arm, standing up, screen turned to the player's face
        m.method_46416(0.0625f, 0.64f, 0f);
        m.method_22907(new org.joml.Quaternionf().rotationX((float) (-Math.PI / 2)));
        m.method_46416(0f, -0.09f, 0f);
        int screenLight = 0xF000F0;
        commands.method_73483(m, class_12249.method_75982(TEX), (entry, vc) -> {
            float w = 0.17f, h = 0.30f, d = 0.03f;
            float x0 = -w / 2, x1 = w / 2, y0 = 0, y1 = h, z0 = -d / 2, z1 = d / 2;
            // front (screen, glowing) faces -Z
            quad(vc, entry, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, 0f, 0f, 0.5f, 1f, 0, 0, -1, screenLight);
            // back
            quad(vc, entry, x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, 0.5f, 0f, 1f, 1f, 0, 0, 1, light);
            // sides (dark frame pixels)
            quad(vc, entry, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, 0.5f, 0f, 0.5625f, 0.0625f, -1, 0, 0, light);
            quad(vc, entry, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, 0.5f, 0f, 0.5625f, 0.0625f, 1, 0, 0, light);
            quad(vc, entry, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, 0.5f, 0f, 0.5625f, 0.0625f, 0, 1, 0, light);
            quad(vc, entry, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, 0.5f, 0f, 0.5625f, 0.0625f, 0, -1, 0, light);
        });
        m.method_22909();
    }

    private static void quad(class_4588 vc, class_4587.class_4665 e, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
                             float u0, float v0, float u1, float v1, float nx, float ny, float nz, int light) {
        vertex(vc, e, ax, ay, az, u0, v1, nx, ny, nz, light);
        vertex(vc, e, bx, by, bz, u1, v1, nx, ny, nz, light);
        vertex(vc, e, cx, cy, cz, u1, v0, nx, ny, nz, light);
        vertex(vc, e, dx, dy, dz, u0, v0, nx, ny, nz, light);
    }

    private static void vertex(class_4588 vc, class_4587.class_4665 e, float x, float y, float z, float u, float v, float nx, float ny, float nz, int light) {
        vc.method_56824(e, x, y, z).method_39415(0xFFFFFFFF).method_22913(u, v).method_22922(class_4608.field_21444).method_60803(light).method_60831(e, nx, ny, nz);
    }
}
