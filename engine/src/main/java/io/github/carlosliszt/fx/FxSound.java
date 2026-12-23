package io.github.carlosliszt.fx;

import com.github.bsideup.jabel.Desugar;

/**
 * Som com as chaves da 1.8, da 1.9 e da 1.13.
 *
 * @param modern chave a partir da 1.13 ({@code block.note_block.pling})
 * @param middle chave da 1.9 à 1.12 ({@code block.note.pling})
 * @param legacy chave do 1.8 ({@code note.pling})
 */
@Desugar
public record FxSound(String modern, String middle, String legacy) {

    public static final FxSound CLICK = of("ui.button.click", "ui.button.click", "random.click");
    public static final FxSound NOTE_PLING = of("block.note_block.pling", "block.note.pling", "note.pling");
    public static final FxSound NOTE_BASS = of("block.note_block.bass", "block.note.bass", "note.bass");
    public static final FxSound LEVEL_UP = of("entity.player.levelup", "entity.player.levelup", "random.levelup");
    public static final FxSound ORB_PICKUP = of("entity.experience_orb.pickup", "entity.experience_orb.pickup", "random.orb");
    public static final FxSound ITEM_PICKUP = of("entity.item.pickup", "entity.item.pickup", "random.pop");
    public static final FxSound EXPLODE = of("entity.generic.explode", "entity.generic.explode", "random.explode");
    public static final FxSound THUNDER = of("entity.lightning_bolt.thunder", "entity.lightning.thunder", "ambient.weather.thunder");
    public static final FxSound GLASS_BREAK = of("block.glass.break", "block.glass.break", "dig.glass");
    public static final FxSound STONE_BREAK = of("block.stone.break", "block.stone.break", "dig.stone");
    public static final FxSound ANVIL_LAND = of("block.anvil.land", "block.anvil.land", "random.anvil_land");
    public static final FxSound FIRE_IGNITE = of("item.flintandsteel.use", "item.flintandsteel.use", "fire.ignite");
    public static final FxSound FIZZ = of("block.fire.extinguish", "block.fire.extinguish", "random.fizz");
    public static final FxSound PORTAL_TRAVEL = of("block.portal.travel", "block.portal.travel", "portal.travel");
    public static final FxSound ENDERMAN_TELEPORT = of("entity.enderman.teleport", "entity.endermen.teleport", "mob.endermen.portal");
    public static final FxSound DRAGON_GROWL = of("entity.ender_dragon.growl", "entity.enderdragon.growl", "mob.enderdragon.growl");
    public static final FxSound WITHER_SPAWN = of("entity.wither.spawn", "entity.wither.spawn", "mob.wither.spawn");
    public static final FxSound FIREWORK_LAUNCH = of("entity.firework_rocket.launch", "entity.firework.launch", "fireworks.launch");
    public static final FxSound FIREWORK_BLAST = of("entity.firework_rocket.blast", "entity.firework.blast", "fireworks.blast");

    public static FxSound of(String modern, String middle, String legacy) {
        return new FxSound(modern, middle, legacy);
    }

    /**
     * Som de resource pack.
     */
    public static FxSound of(String key) {
        return new FxSound(key, key, key);
    }
}
