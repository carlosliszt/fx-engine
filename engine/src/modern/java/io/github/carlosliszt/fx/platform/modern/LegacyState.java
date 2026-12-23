/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.modern;

import com.github.bsideup.jabel.Desugar;
import org.bukkit.Material;

/**
 * Block state from 1.9 to 1.12.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
@Desugar
record LegacyState(Material material, byte data) {
}
