/*
 * Decompiled with CFR 0.152.
 */
package hook.module;

import hook.utils.EncryptedString;

public enum Category {
    COMBAT(EncryptedString.of("Combat")),
    RENDER(EncryptedString.of("ESP")),
    DONUT(EncryptedString.of("Base Finder")),
    MISC(EncryptedString.of("Survival")),
    AUTOMATION(EncryptedString.of("Utility")),
    BOTS(EncryptedString.of("Bots")),
    MACROS(EncryptedString.of("Macros")),
    GLAZED(EncryptedString.of("Glazed")),
    VISUALS(EncryptedString.of("Visuals")),
    CLIENT(EncryptedString.of("Client"));

    public final CharSequence name;

    private Category(CharSequence nullxx) {
        this.name = nullxx;
    }
}

