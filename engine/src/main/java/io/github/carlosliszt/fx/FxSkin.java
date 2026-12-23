package io.github.carlosliszt.fx;

import com.github.bsideup.jabel.Desugar;
import org.bukkit.entity.Player;

/**
 * @param value     base64 value of the "textures" property
 * @param signature Mojang signature; may be null (1.8 clients then show the default skin on player models)
 */
@Desugar
public record FxSkin(String value, String signature) {

    /**
     * {@code null} if the player has no skin.
     */
    public static FxSkin of(Player player) {
        return FxEngine.platform().skin(player);
    }
}
