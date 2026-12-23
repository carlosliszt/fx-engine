package io.github.carlosliszt.fx.platform.modern;

import com.github.bsideup.jabel.Desugar;
import org.bukkit.Material;

/** Block state from 1.9 to 1.12. */
@Desugar
record LegacyState(Material material, byte data) {
}
