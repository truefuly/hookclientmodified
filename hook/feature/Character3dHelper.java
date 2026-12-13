/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.fabricmc.api.EnvType
 *  net.fabricmc.api.Environment
 */
package hook.feature;

import hook.feature.BakedCharacterAsset;
import hook.feature.CharacterDefinition;
import hook.feature.LocalCharacterAssetLibrary;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(value=EnvType.CLIENT)
public final class Character3dHelper {
    /** Neighbor stays first: it replaces a saved character that no longer exists. Authors: assets/hook/characters/CREDITS.md */
    private static final List<CharacterDefinition> BUILT_IN = List.of(
            BakedCharacterAsset.builtIn("neighbor", "Neighbor", "/assets/hook/characters/neighbor.anc"),
            BakedCharacterAsset.builtIn("tung_sahur", "Tung Tung Tung Sahur", "/assets/hook/characters/tung_tung_sahur.anc"),
            BakedCharacterAsset.builtIn("six_seven", "67", "/assets/hook/characters/six_seven.anc"),
            BakedCharacterAsset.builtIn("six_seven_kid", "67 Kid", "/assets/hook/characters/six_seven_kid.anc"),
            BakedCharacterAsset.builtIn("spongebob", "SpongeBob", "/assets/hook/characters/spongebob.anc"),
            BakedCharacterAsset.builtIn("batman", "Batman", "/assets/hook/characters/batman.anc"),
            BakedCharacterAsset.builtIn("skibidi_toilet", "Skibidi Toilet", "/assets/hook/characters/skibidi_toilet.anc"),
            BakedCharacterAsset.builtIn("dancing_banana", "Dancing Banana", "/assets/hook/characters/dancing_banana.anc"),
            BakedCharacterAsset.builtIn("rico", "Rico", "/assets/hook/characters/rico.anc"),
            BakedCharacterAsset.builtIn("bonnie", "Bonnie", "/assets/hook/characters/bonnie.anc"),
            BakedCharacterAsset.builtIn("ghost_azrael", "Ghost Azrael", "/assets/hook/characters/ghost_azrael.anc"),
            BakedCharacterAsset.builtIn("juri_han", "Juri Han", "/assets/hook/characters/juri_han.anc"),
            BakedCharacterAsset.builtIn("verity", "Verity Monster", "/assets/hook/characters/verity.anc"),
            BakedCharacterAsset.builtIn("breckie_hill", "Breckie Hill", "/assets/hook/characters/breckie_hill.anc"),
            BakedCharacterAsset.builtIn("charlie_kirk", "Charlie Kirk", "/assets/hook/characters/charlie_kirk.anc"));
    private static volatile List<CharacterDefinition> designs = BUILT_IN;

    private Character3dHelper() {
    }

    /** Built-in characters have the same id for everybody, so other HookVisuals players can show them. */
    static boolean shareable(String id) {
        for (CharacterDefinition def : BUILT_IN) if (def.id().equals(id)) return true;
        return false;
    }

    static boolean isBuiltIn(CharacterDefinition def) {
        return BUILT_IN.contains(def);
    }

    public static List<CharacterDefinition> all() {
        return designs;
    }

    static boolean refresh() {
        ArrayList<CharacterDefinition> updated = new ArrayList<CharacterDefinition>(BUILT_IN);
        ArrayList<String> knownNames = new ArrayList<String>(Character3dHelper.names(BUILT_IN));
        for (BakedCharacterAsset asset : LocalCharacterAssetLibrary.scan()) {
            if (knownNames.contains(asset.name())) continue;
            knownNames.add(asset.name());
            updated.add(asset);
        }
        List<CharacterDefinition> previous = designs;
        designs = List.copyOf(updated);
        if (previous.size() != updated.size()) {
            return true;
        }
        for (int index = 0; index < updated.size(); ++index) {
            if (previous.get(index).id().equals(((CharacterDefinition)updated.get(index)).id())) continue;
            return true;
        }
        return false;
    }

    static List<String> names() {
        return Character3dHelper.names(designs);
    }

    private static List<String> names(List<CharacterDefinition> definitions) {
        ArrayList<String> result = new ArrayList<String>(definitions.size());
        for (CharacterDefinition definition : definitions) {
            result.add(definition.name());
        }
        return result;
    }

    static CharacterDefinition byName(String name) {
        for (CharacterDefinition definition : designs) {
            if (!definition.name().equals(name)) continue;
            return definition;
        }
        return designs.get(0);
    }
}

