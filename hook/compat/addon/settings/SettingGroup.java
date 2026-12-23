/*
 * Decompiled with CFR 0.152.
 */
package hook.compat.addon.settings;

import hook.compat.addon.settings.Setting;
import hook.compat.addon.settings.SettingGroups;

public final class SettingGroup {
    private final SettingGroups owner;
    private final String name;

    SettingGroup(SettingGroups owner, String name) {
        this.owner = owner;
        this.name = name;
    }

    public String name() {
        return this.name;
    }

    public <T> Setting<T> add(Setting<T> setting) {
        this.owner.register(setting);
        return setting;
    }
}

