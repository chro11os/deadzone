package dev.deadzone;

import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CardsTest {
    @Test
    void handIsThreeDifferentCards() {
        for (int seed = 0; seed < 200; seed++) {
            List<Cards.Card> hand = Cards.roll(RandomSource.create(seed), Cards.HAND, false);
            assertEquals(3, hand.size());
            assertEquals(3, new HashSet<>(hand).size());
        }
    }

    @Test
    void enemiesOnlyGetCardsThatWorkForThem() {
        for (int seed = 0; seed < 200; seed++)
            for (Cards.Card c : Cards.roll(RandomSource.create(seed), 3, true)) assertTrue(c.npc(), c.title);
    }

    @Test
    void thereAre24Cards() {
        assertEquals(24, Cards.Card.values().length);
    }
}
