package io.github.carlosliszt.fx;

import com.github.bsideup.jabel.Desugar;
import org.bukkit.entity.Player;

/**
 * @param value     valor base64 da propriedade "textures"
 * @param signature assinatura da Mojang; pode ser nula (sem ela, o cliente 1.8 mostra a skin padrão em modelos de jogador)
 */
@Desugar
public record FxSkin(String value, String signature) {

    /**
     * {@code null} se o jogador não tiver skin.
     */
    public static FxSkin of(Player player) {
        return FxEngine.platform().skin(player);
    }
}
