package br.com.masmorra.shared.domain;

import com.github.f4b6a3.uuid.UuidCreator;

import java.util.UUID;

/** Geração de identidades: UUID v7 (ordenado no tempo, não fragmenta o índice). */
public final class Ids {

    private Ids() {
    }

    public static UUID novo() {
        return UuidCreator.getTimeOrderedEpoch();
    }
}
