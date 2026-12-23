/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform;

/**
 * Position packed in a {@code long}: 26 bits for x and z, 12 for y.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class BlockKey {

    private BlockKey() {
    }

    public static long of(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    public static int x(long key) {
        return (int) (key >> 38);
    }

    public static int y(long key) {
        return (int) (key << 52 >> 52);
    }

    public static int z(long key) {
        return (int) (key << 26 >> 38);
    }
}
