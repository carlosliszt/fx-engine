package io.github.carlosliszt.fxexample;

import io.github.carlosliszt.fx.FxEngine;
import io.github.carlosliszt.fxexample.effect.HelixEffect;
import io.github.carlosliszt.fxexample.effect.MeteorEffect;
import io.github.carlosliszt.fxexample.effect.RelicsEffect;
import org.bukkit.plugin.java.JavaPlugin;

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
        // Remove do cliente tudo o que ainda estiver tocando.
        FxEngine.shutdown();
    }
}
