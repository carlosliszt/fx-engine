package io.github.carlosliszt.fx.platform.modern;

import io.github.carlosliszt.fx.FxMaterials;
import io.github.carlosliszt.fx.FxSkin;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Texturas de cabeças e skins. Antes da 1.18.1, usa o {@code GameProfile}.
 */
final class ModernSkins {

    private static final Class<?> PROFILE = Api.type("org.bukkit.profile.PlayerProfile");
    private static final Class<?> TEXTURES = Api.type("org.bukkit.profile.PlayerTextures");
    private static final Api.Call CREATE = Api.method(Bukkit.class, "createPlayerProfile", UUID.class, String.class);
    private static final Api.Call GET_TEXTURES = Api.method(PROFILE, "getTextures");
    private static final Api.Call SET_TEXTURES = Api.method(PROFILE, "setTextures", TEXTURES);
    private static final Api.Call SET_SKIN = Api.method(TEXTURES, "setSkin", URL.class);
    private static final Api.Call SET_OWNER = Api.method(SkullMeta.class, "setOwnerProfile", PROFILE);

    private static final Pattern URL_IN_TEXTURE = Pattern.compile("\"url\"\\s*:\\s*\"([^\"]+)\"");
    private static final String NAME = "fx";

    private ModernSkins() {
    }

    static boolean hasProfiles() {
        return CREATE.exists();
    }

    static Object profile(String texture) {
        Object profile = CREATE.on(null, UUID.randomUUID(), NAME);
        Object textures = GET_TEXTURES.on(profile);
        SET_SKIN.on(textures, url(texture));
        SET_TEXTURES.on(profile, textures);
        return profile;
    }

    static URL url(String texture) {
        Matcher matcher = URL_IN_TEXTURE.matcher(new String(Base64.getDecoder().decode(texture), StandardCharsets.UTF_8));
        if (!matcher.find()) throw new IllegalArgumentException("textura sem o endereço da skin");
        try {
            return new URL(matcher.group(1));
        } catch (MalformedURLException exception) {
            throw new IllegalArgumentException("textura com endereço inválido", exception);
        }
    }

    @SuppressWarnings("deprecation")
    static ItemStack skull(String texture) {
        Material modern = FxMaterials.find("PLAYER_HEAD");
        // 3 é a cabeça de jogador.
        ItemStack item = modern != null ? new ItemStack(modern) : new ItemStack(FxMaterials.of("SKULL_ITEM"), 1, (short) 3);
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        if (SET_OWNER.exists()) {
            SET_OWNER.on(meta, profile(texture));
        } else {
            setGameProfile(meta, texture);
        }
        item.setItemMeta(meta);
        return item;
    }

    private static void setGameProfile(SkullMeta meta, String texture) {
        try {
            Class<?> profileType = Class.forName("com.mojang.authlib.GameProfile");
            Class<?> propertyType = Class.forName("com.mojang.authlib.properties.Property");
            Object profile = profileType.getConstructor(UUID.class, String.class).newInstance(UUID.randomUUID(), NAME);
            Object properties = profileType.getMethod("getProperties").invoke(profile);
            Object property = propertyType.getConstructor(String.class, String.class).newInstance("textures", texture);
            method(properties.getClass(), "put", 2).invoke(properties, "textures", property);
            assign(meta, profileType, profile);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("não deu para montar a cabeça com textura", exception);
        }
    }

    private static void assign(SkullMeta meta, Class<?> profileType, Object profile) throws ReflectiveOperationException {
        try {
            // A partir da 1.15, este método também atualiza a cópia salva no item.
            Method setter = meta.getClass().getDeclaredMethod("setProfile", profileType);
            setter.setAccessible(true);
            setter.invoke(meta, profile);
        } catch (NoSuchMethodException exception) {
            Field field = meta.getClass().getDeclaredField("profile");
            field.setAccessible(true);
            field.set(meta, profile);
        }
    }

    /**
     * Lê do perfil da Mojang, cujos métodos mudam de nome entre versões.
     */
    static FxSkin of(Player player) {
        try {
            Object profile = player.getClass().getMethod("getProfile").invoke(player);
            Object properties = first(profile, "getProperties", "properties");
            Object textures = method(properties.getClass(), "get", 1).invoke(properties, "textures");
            for (Object property : (Iterable<?>) textures) {
                return new FxSkin((String) first(property, "getValue", "value"), (String) first(property, "getSignature", "signature"));
            }
        } catch (ReflectiveOperationException exception) {
            // Perfil em formato desconhecido: usa a skin padrão.
        }
        return null;
    }

    private static Object first(Object target, String... names) throws ReflectiveOperationException {
        for (String name : names) {
            Api.Call call = Api.method(target.getClass(), name);
            if (call.exists()) return call.on(target);
        }
        throw new NoSuchMethodException(target.getClass().getName() + "." + names[0]);
    }

    private static Method method(Class<?> owner, String name, int parameters) throws NoSuchMethodException {
        for (Method method : owner.getMethods()) {
            if (method.getName().equals(name) && method.getParameterCount() == parameters) return method;
        }
        throw new NoSuchMethodException(owner.getName() + "." + name);
    }
}
