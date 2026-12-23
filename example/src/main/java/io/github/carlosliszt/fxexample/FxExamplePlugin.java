/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fxexample;

import io.github.carlosliszt.fx.FxEngine;
import io.github.carlosliszt.fxexample.effect.HelixEffect;
import io.github.carlosliszt.fxexample.effect.MeteorEffect;
import io.github.carlosliszt.fxexample.effect.RelicsEffect;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Registers the example effects and the {@code /fx} command.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class FxExamplePlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        FxEngine.init(this);
        FxEngine.register(new HelixEffect(), new MeteorEffect(), new RelicsEffect());

        FxCommand command = new FxCommand(this);
        getCommand("fx").setExecutor(command);
        getCommand("fx").setTabCompleter(command);
    }

    @Override
    public void onDisable() {
        FxEngine.shutdown();
    }
}
