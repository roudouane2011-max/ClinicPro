package com.clinicpro.dental;

import com.clinicpro.domain.DentalProfile;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * FDI tooth numbering sets (Phase 2, Item D1).
 * Adult (permanent): quadrants 1-4 x teeth 1-8 -> 11-18, 21-28, 31-38, 41-48.
 * Child (deciduous): quadrants 5-8 x teeth 1-5 -> 51-55, 61-65, 71-75, 81-85.
 */
public final class FdiTeeth {

    private FdiTeeth() {
    }

    public static final Set<Integer> ADULT = quadrantSet(new int[]{1, 2, 3, 4}, 8);
    public static final Set<Integer> CHILD = quadrantSet(new int[]{5, 6, 7, 8}, 5);

    private static Set<Integer> quadrantSet(int[] quadrants, int teethPerQuadrant) {
        return IntStream.of(quadrants)
                .boxed()
                .flatMap(q -> IntStream.rangeClosed(1, teethPerQuadrant).mapToObj(t -> q * 10 + t))
                .collect(Collectors.toUnmodifiableSet());
    }

    public static Set<Integer> forDentition(DentalProfile.Dentition dentition) {
        return dentition == DentalProfile.Dentition.CHILD ? CHILD : ADULT;
    }

    public static boolean isValid(DentalProfile.Dentition dentition, int toothFdi) {
        return forDentition(dentition).contains(toothFdi);
    }
}
