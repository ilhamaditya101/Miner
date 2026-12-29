package com.silverite.miner.entity;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Kotak collision dalam koordinat lokal model (blok). y dihitung dari dasar model. */
public record CollisionBox(double width, double height, double depth,
                           double offsetX, double offsetY, double offsetZ) {

    public static String serialize(List<CollisionBox> boxes) {
        return boxes.stream()
                .map(b -> String.format(Locale.ROOT, "%.3f,%.3f,%.3f,%.3f,%.3f,%.3f",
                        b.width, b.height, b.depth, b.offsetX, b.offsetY, b.offsetZ))
                .collect(Collectors.joining(";"));
    }
}
