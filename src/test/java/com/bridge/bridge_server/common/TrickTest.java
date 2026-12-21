package com.bridge.bridge_server.common;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
public class TrickTest {
    @Test
    public void testPutCard() {
        Trick t = new Trick(0);
        Card c1 = new Card(3, 1);
        Card c2 = new Card(4, 1);
        Card c3 = new Card(5, 1);
        Card c4 = new Card(6, 1);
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

        t = new Trick(1);
        c1 = new Card(3, 1);
        c2 = new Card(4, 1);
        c3 = new Card(5, 1);
        c4 = new Card(6, 1);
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

        t = new Trick(2);
        c1 = new Card(3, 1);
        c2 = new Card(4, 1);
        c3 = new Card(5, 1);
        c4 = new Card(6, 1);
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

        t = new Trick(3);
        c1 = new Card(3, 1);
        c2 = new Card(4, 1);
        c3 = new Card(5, 1);
        c4 = new Card(6, 1);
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
        Trick t = new Trick(0);
        Card c1 = new Card(8, 1);
        Card c2 = new Card(10, 1);
        Card c3 = new Card(12, 1);
        Card c4 = new Card(14, 1);

        t.putCard(c1);
        t.putCard(c2);
        t.putCard(c3);
        t.putCard(c4);

        assertEquals(3, t.getWinner(0));
        assertEquals(3, t.getWinner(1));
        assertEquals(3, t.getWinner(2));
        assertEquals(3, t.getWinner(3));
        assertEquals(3, t.getWinner(4));

        t = new Trick(0);

        t.putCard(c2);
        t.putCard(c3);
        t.putCard(c4);
        t.putCard(c1);

        assertEquals(2, t.getWinner(0));
        assertEquals(2, t.getWinner(1));
        assertEquals(2, t.getWinner(2));
        assertEquals(2, t.getWinner(3));
        assertEquals(2, t.getWinner(4));

        t = new Trick(0);

        t.putCard(c3);
        t.putCard(c4);
        t.putCard(c1);
        t.putCard(c2);

        assertEquals(1, t.getWinner(0));
        assertEquals(1, t.getWinner(1));
        assertEquals(1, t.getWinner(2));
        assertEquals(1, t.getWinner(3));
        assertEquals(1, t.getWinner(4));

        t = new Trick(0);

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
