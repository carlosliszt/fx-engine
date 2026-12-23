/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx;

import com.github.bsideup.jabel.Desugar;
import org.bukkit.inventory.ItemStack;

/**
 * Appearance of the player used in {@link Corpse}.
 *
 * @author Carlos Miguel
 * @param skin    {@code null} uses the default one
 * @param armor   in {@code getArmorContents()} order; items may be null
 * @param hand    may be null
 * @param nameTag name above the model; empty to hide it
 * @param name    player name; empty if there is none
 * @since 1.0.0
 */
@Desugar
public record FxVictim(FxSkin skin, ItemStack[] armor, ItemStack hand, String nameTag, String name) {

    public FxVictim {
        nameTag = nameTag == null ? "" : nameTag;
        name = name == null ? "" : name;
    }

    public FxVictim(FxSkin skin, ItemStack[] armor, ItemStack hand, String nameTag) {
        this(skin, armor, hand, nameTag, nameTag);
    }
}
