/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.class_310
 */
package hook.module;

import hook.Hook;
import hook.manager.EventManager;
import hook.module.Category;
import hook.module.setting.Setting;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.class_310;

public abstract class Module
implements Serializable {
    private final List<Setting> settings = new ArrayList<Setting>();
    protected final EventManager EVENT_BUS = Hook.INSTANCE.getEventBus();
    protected class_310 mc = class_310.method_1551();
    private CharSequence name;
    private CharSequence description;
    private boolean enabled;
    private int keybind;
    private Category category;
    /** Drawn by the client (registered as Render / Visuals): hidden in Anti Screenshare's clean frame wherever the layout files it. */
    private final boolean visual;
    /** Section inside the category tab (Sword, Crystal, Entities...), set by ModuleLayout. */
    private String sub = "Other";
    private final boolean i = false;

    public Module(CharSequence name, CharSequence description, int keybind, Category category) {
        this.name = name;
        this.description = description;
        this.enabled = false;
        this.keybind = keybind;
        this.category = category;
        this.visual = category == Category.RENDER || category == Category.VISUALS;
    }

    public String getSub() {
        return this.sub;
    }

    public void setSub(String sub) {
        this.sub = sub == null ? "Other" : sub;
    }

    public void toggle() {
        if (!this.enabled) {
            // empty if block
        }
        boolean bl = this.enabled = !this.enabled;
        if (this.enabled) {
            this.onEnable();
        } else {
            this.onDisable();
        }
    }

    public CharSequence getName() {
        return this.name;
    }

    public boolean isEnabled() {
        // Anti Screenshare clean frame: render / visual modules count as off, so their drawing (ESP, nametags...) is skipped
        if (this.enabled && this.visual) {
            if (hook.feature.AntiScreenshareModule.CLEAN_PASS) return false;
            if (hook.feature.AntiScreenshareModule.FULL_PASS) {
                hook.feature.AntiScreenshareModule.CLIENT_DREW = true;
                // asked while the world itself is drawn (not into the client layer): it may change the world image,
                // so the clean frame has to render the world again
                if (!hook.feature.AntiScreenshareModule.LAYER_ON && !hook.feature.AntiScreenshareModule.PAST_WORLD)
                {
                    hook.feature.AntiScreenshareModule.WORLD_DIRTY = true;
                    if (hook.feature.AntiScreenshareTest.ENABLED) hook.feature.AntiScreenshareTest.dirtyBy(String.valueOf(this.getName()));
                }
            }
        }
        return this.enabled;
    }

    public CharSequence getDescription() {
        return this.description;
    }

    public int getKeybind() {
        return this.keybind;
    }

    public Category getCategory() {
        return this.category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public void setName(CharSequence name) {
        this.name = name;
    }

    public void setDescription(CharSequence description) {
        this.description = description;
    }

    public void setKeybind(int keybind) {
        this.keybind = keybind;
    }

    public List<Setting> getSettings() {
        return this.settings;
    }

    public void onEnable() {
    }

    public void onDisable() {
    }

    public void addSetting(Setting setting) {
        this.settings.add(setting);
    }

    public void addSettings(Setting ... a) {
        this.settings.addAll(Arrays.asList(a));
    }

    /**
     * Keeps a module simple: the given fine-tuning settings stay hidden behind one "More Settings" switch at the end.
     * Call it at the end of the constructor, after addSettings and other visibility rules.
     */
    protected hook.module.setting.BooleanSetting moreSettings(Setting... advanced) {
        hook.module.setting.BooleanSetting more = new hook.module.setting.BooleanSetting(hook.utils.EncryptedString.of("More Settings"), false)
                .setDescription(hook.utils.EncryptedString.of("Shows the extra fine-tuning options"));
        this.settings.add(more);
        hook.module.setting.SettingVisibility.advanced(more::getValue, advanced);
        return more;
    }

    /** Moves the given settings behind this module's "More Settings" switch (adds the switch when there is none). */
    public void hideAdvanced(Setting... advanced) {
        if (advanced.length == 0) return;
        for (Setting s : this.settings) {
            if (s instanceof hook.module.setting.BooleanSetting b && "More Settings".equals(String.valueOf(s.getName()))) {
                hook.module.setting.SettingVisibility.advanced(b::getValue, advanced);
                return;
            }
        }
        this.moreSettings(advanced);
    }

    /** Puts every setting of this module back to its default (keybinds stay). */
    public void resetSettings() {
        for (Object s : this.getSettings()) {
            try {
                if (s instanceof hook.module.setting.BooleanSetting b) b.setValue(b.getDefaultValue());
                else if (s instanceof hook.module.setting.NumberSetting n) n.getValue(n.getDefaultValue());
                else if (s instanceof hook.module.setting.ModeSetting<?> m) m.setModeIndex(m.getOriginalValue());
                else if (s instanceof hook.module.setting.RgbSetting c) c.setArgb(c.getDefault());
                else if (s instanceof hook.module.setting.ChoiceSetting c) c.resetToDefault();
            } catch (Throwable ignored) {
            }
        }
    }

    public void toggle(boolean enabled) {
        if (enabled) {
            // empty if block
        }
        if (this.enabled != enabled) {
            this.enabled = enabled;
            if (enabled) {
                this.onEnable();
            } else {
                this.onDisable();
            }
        }
    }

    public void setEnabled(boolean enabled) {
        if (enabled) {
            // empty if block
        }
        this.enabled = enabled;
    }
}

