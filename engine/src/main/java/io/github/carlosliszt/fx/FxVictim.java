package io.github.carlosliszt.fx;

import com.github.bsideup.jabel.Desugar;
import org.bukkit.inventory.ItemStack;

/**
 * Aparência do jogador usado em {@link Corpse}.
 *
 * @param skin    {@code null} usa a padrão
 * @param armor   na ordem de {@code getArmorContents()}; itens podem ser nulos
 * @param hand    pode ser nulo
 * @param nameTag nome acima do modelo; vazio para ocultar
 * @param name    nome do jogador; vazio se não houver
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
