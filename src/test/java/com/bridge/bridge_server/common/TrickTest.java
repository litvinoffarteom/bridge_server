package com.bridge.bridge_server.common;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
public class TrickTest {
    @Test
    public void testPutCard() {
        Trick t = Trick.Trick_of(0);
        Card c1 = Card.Card_of(3, 1);
        Card c2 = Card.Card_of(4, 1);
        Card c3 = Card.Card_of(5, 1);
        Card c4 = Card.Card_of(6, 1);
        t.putCard(c1);
        assertEquals(c1, t.getCardByIndex(0));
        t.putCard(c2);
        assertEquals(c2, t.getCardByIndex(1));
        t.putCard(c3);
        assertEquals(c3, t.getCardByIndex(2));
        t.putCard(c4);
        assertEquals(c4, t.getCardByIndex(3));

        assertEquals(c1, t.getCardByIndex(0));
        assertEquals(c2, t.getCardByIndex(1));
        assertEquals(c3, t.getCardByIndex(2));
        assertEquals(c4, t.getCardByIndex(3));

        t = Trick.Trick_of(1);
        c1 = Card.Card_of(3, 1);
        c2 = Card.Card_of(4, 1);
        c3 = Card.Card_of(5, 1);
        c4 = Card.Card_of(6, 1);
        t.putCard(c2);
        assertEquals(c2, t.getCardByIndex(1));
        t.putCard(c3);
        assertEquals(c3, t.getCardByIndex(2));
        t.putCard(c4);
        assertEquals(c4, t.getCardByIndex(3));
        t.putCard(c1);
        assertEquals(c1, t.getCardByIndex(0));

        assertEquals(c2, t.getCardByIndex(1));
        assertEquals(c3, t.getCardByIndex(2));
        assertEquals(c4, t.getCardByIndex(3));
        assertEquals(c1, t.getCardByIndex(0));

        t = Trick.Trick_of(2);
        c1 = Card.Card_of(3, 1);
        c2 = Card.Card_of(4, 1);
        c3 = Card.Card_of(5, 1);
        c4 = Card.Card_of(6, 1);
        t.putCard(c3);
        assertEquals(c3, t.getCardByIndex(2));
        t.putCard(c4);
        assertEquals(c4, t.getCardByIndex(3));
        t.putCard(c1);
        assertEquals(c1, t.getCardByIndex(0));
        t.putCard(c2);
        assertEquals(c2, t.getCardByIndex(1));

        assertEquals(c3, t.getCardByIndex(2));
        assertEquals(c4, t.getCardByIndex(3));
        assertEquals(c1, t.getCardByIndex(0));
        assertEquals(c2, t.getCardByIndex(1));

        t = Trick.Trick_of(3);
        c1 = Card.Card_of(3, 1);
        c2 = Card.Card_of(4, 1);
        c3 = Card.Card_of(5, 1);
        c4 = Card.Card_of(6, 1);
        t.putCard(c4);
        assertEquals(c4, t.getCardByIndex(3));
        t.putCard(c1);
        assertEquals(c1, t.getCardByIndex(0));
        t.putCard(c2);
        assertEquals(c2, t.getCardByIndex(1));
        t.putCard(c3);
        assertEquals(c3, t.getCardByIndex(2));

        assertEquals(c4, t.getCardByIndex(3));
        assertEquals(c1, t.getCardByIndex(0));
        assertEquals(c2, t.getCardByIndex(1));
        assertEquals(c3, t.getCardByIndex(2));
    }

    @Test
    public void testOneSuitWinner() {
        Trick t = Trick.Trick_of(0);
        Card c1 = Card.Card_of(8, 1);
        Card c2 = Card.Card_of(10, 1);
        Card c3 = Card.Card_of(12, 1);
        Card c4 = Card.Card_of(14, 1);

        t.putCard(c1);
        t.putCard(c2);
        t.putCard(c3);
        t.putCard(c4);

        assertEquals(3, t.getWinner(0));
        assertEquals(3, t.getWinner(1));
        assertEquals(3, t.getWinner(2));
        assertEquals(3, t.getWinner(3));
        assertEquals(3, t.getWinner(4));

        t = Trick.Trick_of(0);

        t.putCard(c2);
        t.putCard(c3);
        t.putCard(c4);
        t.putCard(c1);

        assertEquals(2, t.getWinner(0));
        assertEquals(2, t.getWinner(1));
        assertEquals(2, t.getWinner(2));
        assertEquals(2, t.getWinner(3));
        assertEquals(2, t.getWinner(4));

        t = Trick.Trick_of(0);

        t.putCard(c3);
        t.putCard(c4);
        t.putCard(c1);
        t.putCard(c2);

        assertEquals(1, t.getWinner(0));
        assertEquals(1, t.getWinner(1));
        assertEquals(1, t.getWinner(2));
        assertEquals(1, t.getWinner(3));
        assertEquals(1, t.getWinner(4));

        t = Trick.Trick_of(0);

        t.putCard(c4);
        t.putCard(c1);
        t.putCard(c2);
        t.putCard(c3);

        assertEquals(0, t.getWinner(0));
        assertEquals(0, t.getWinner(1));
        assertEquals(0, t.getWinner(2));
        assertEquals(0, t.getWinner(3));
        assertEquals(0, t.getWinner(4));
    }
}
