package io.github.carlosliszt.fx.platform.modern;

import com.github.bsideup.jabel.Desugar;
import org.bukkit.Material;

/** Estado de bloco da 1.9 à 1.12. */
@Desugar
record LegacyState(Material material, byte data) {
}
