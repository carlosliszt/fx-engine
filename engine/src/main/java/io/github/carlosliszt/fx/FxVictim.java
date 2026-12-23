package io.github.carlosliszt.fx;

import com.mojang.authlib.properties.Property;
import org.bukkit.inventory.ItemStack;

/**
 * Aparência de quem morreu, para os efeitos mostrarem o modelo dele.
 *
 * @param textures propriedade "textures" da skin; {@code null} usa a skin padrão
 * @param armor    botas, calças, peitoral e capacete (como {@code getArmorContents()}); itens podem ser nulos
 * @param hand     item na mão; pode ser nulo
 * @param nameTag  nome acima do modelo; vazio para ocultar
 * @param name     nome de quem morreu (o nick que os outros veem), para efeitos que escrevem o nome; vazio se não houver
 */
public record FxVictim(Property textures, ItemStack[] armor, ItemStack hand, String nameTag, String name) {

    public FxVictim {
        nameTag = nameTag == null ? "" : nameTag;
        name = name == null ? "" : name;
    }

    public FxVictim(Property textures, ItemStack[] armor, ItemStack hand, String nameTag) {
        this(textures, armor, hand, nameTag, nameTag);
    }
}
