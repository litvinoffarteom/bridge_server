package com.bridge.bridge_server.ai.bot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.bridge.bridge_server.common.Card;
import com.bridge.bridge_server.common.Trick;

/**
 * Логика розыгрыша, общая для всех ботов.
 *
 * <p>Все решения принимаются только по открытой информации: рука бота, текущая взятка,
 * сыгранные карты и контракт. {@code errorRate > 0} добавляет редкие «человеческие»
 * ошибки для простого бота; при {@code errorRate == 0} бот всегда выбирает
 * оптимальный по своей модели ход и никогда не нарушает правила.
 */
final class CardPlay {

    private CardPlay() {
    }

    /** Выбрать легальную карту. */
    static Card chooseCard(BotContext context, double errorRate) {
        List<Card> legal = context.legalCards();
        if (legal.isEmpty()) return null;
        if (errorRate > 0 && context.random().nextDouble() < errorRate) {
            return legal.get(context.random().nextInt(legal.size()));
        }
        return bestCard(context, legal);
    }

    private static Card bestCard(BotContext context, List<Card> legal) {
        Trick trick = context.currentTrick();
        int leadSuit = context.leadSuit();
        int trump = context.trump();
        boolean weAreDeclarer = context.declarer() != null && context.seat() != null
                && context.seat().ordinal() % 2 == context.declarer().ordinal() % 2;
        boolean weDefend = context.declarer() != null && !weAreDeclarer;

        if (trick == null || leadSuit < 0) {
            return chooseLead(context, legal, trump, weAreDeclarer, weDefend);
        }
        int position = trickPosition(trick, context.seat() == null ? trick.getFirst() : context.seat().ordinal());
        if (position == 0) {
            return chooseLead(context, legal, trump, weAreDeclarer, weDefend);
        }
        // Если мы уже выиграли эту взятку (первая/вторая рука), не перебиваем партнёра
        int currentWinner = trick.getWinner(trump);
        if (currentWinner >= 0 && context.seat() != null
                && currentWinner % 2 == context.seat().ordinal() % 2) {
            return discard(context, legal, leadSuit, trump, weAreDeclarer, weDefend);
        }
        // Если до нас уже пошли в масть, а мы её не имеет — козыряем только при необходимости
        if (position == 2 && !weAreDeclarer && !hasSuit(context.hand(), leadSuit)
                && trump >= 0 && hasSuit(legal, trump)) {
            Card lead = trick.getCardByIndex(trick.getFirst());
            int winner = trick.getWinner(trump);
            boolean opponentsWinning = winner < 0 || winner % 2 != context.seat().ordinal() % 2;
            if (opponentsWinning && lead.getSuit() != trump) {
                Card ruff = cheapestWinner(legal.stream().filter(c -> c.getSuit() == trump).toList(),
                        lead.getCost(), trump, context);
                if (ruff != null) return ruff;
            }
        }
        // Если до нас уже пошли в масть и мы в неё ходим — перебиваем только если партнёр не выигрывает
        if (position == 2 && hasSuit(legal, leadSuit)) {
            Card lead = trick.getCardByIndex(trick.getFirst());
            int winner = trick.getWinner(trump);
            boolean opponentsWinning = winner < 0 || winner % 2 != context.seat().ordinal() % 2;
            if (opponentsWinning) {
                Card cheapest = cheapestWinner(legal.stream().filter(c -> c.getSuit() == leadSuit).toList(),
                        winner < 0 ? lead.getCost() : trick.getCardByIndex(winner).getCost(), leadSuit, context);
                if (cheapest != null) return cheapest;
            }
        }
        if (position == 3) {
            return chooseFourthHand(context, legal, leadSuit, trump, weAreDeclarer, weDefend);
        }
        return chooseMiddleHand(context, legal, leadSuit, trump, position, weAreDeclarer, weDefend);
    }

    /** Первый ход во взятке. */
    private static Card chooseLead(BotContext context, List<Card> legal, int trump,
            boolean weAreDeclarer, boolean weDefend) {
        List<Card> candidates = new ArrayList<>(legal);
        candidates.sort(Comparator.comparingInt(card -> leadScore(context, card, trump, weAreDeclarer, weDefend)));
        int best = candidates.get(0).getCost() + candidates.get(0).getSuit() * 20;
        List<Card> tied = new ArrayList<>();
        for (Card card : candidates) {
            if (card.getCost() + card.getSuit() * 20 == best) tied.add(card);
        }
        return tied.get(context.random().nextInt(tied.size()));
    }

    private static int leadScore(BotContext context, Card card, int trump,
            boolean weAreDeclarer, boolean weDefend) {
        int suit = card.getSuit();
        int cost = card.getCost();
        int len = suitLength(context.hand(), suit);
        int remaining = unseenHigherCards(context, suit, cost);
        int score = 0;

        if (weDefend) {
            // Защитник: сначала отбираем козыря у декларанта, если он ещё не исчерпан
            if (trump >= 0 && suit == trump && len >= 2 && cost >= 11
                    && trumpLength(context) >= 2) {
                score -= 40;
            }
            // Старшая карта из короткой масти — активная атака
            if (remaining == 0 && len <= 3) score -= 25;
            // Длинная масть, где у партнёра могут быть старшие карты
            if (len >= 4 && cost >= 10) score -= 12;
            // Избегаем хода из масти, где за нами остались младшие карты без старших
            if (remaining > 0 && cost < 11 && len <= 2) score += 15;
            // Не ходим под козыри, если козырей у нас мало
            if (trump >= 0 && suit != trump && trumpLength(context) <= 1) score += 6;
        } else {
            // Декларант: разыгрываем длинную масть, сохраняя входы
            if (trump >= 0 && suit == trump && len >= 3 && cost >= 11) score -= 20;
            if (len >= 4 && cost >= 11 && remaining <= 2) score -= 18;
            if (remaining == 0 && len >= 2) score -= 10;
            // Не трогаем короткую масть без туза/короля
            if (len <= 2 && cost < 13) score += 12;
        }

        // Младшая карта из масти, если старшие не выигрывают наверняка
        if (remaining > 0 && cost < 14) score += 3;
        // Не отдаём даму/короля под старшие карты противника
        if (cost == 12 && remaining > 0) score += 5;
        if (cost == 13 && remaining > 0) score += 4;
        return score;
    }

    /** Третья рука: играем максимально, но экономим старшие карты при возможности. */
    private static Card chooseMiddleHand(BotContext context, List<Card> legal, int leadSuit,
            int trump, int position, boolean weAreDeclarer, boolean weDefend) {
        Card lead = context.currentTrick().getCardByIndex(context.currentTrick().getFirst());
        int leadCost = lead.getCost();
        boolean ruffing = leadSuit != trump && trump >= 0;

        List<Card> following = new ArrayList<>();
        List<Card> ruffs = new ArrayList<>();
        for (Card card : legal) {
            if (card.getSuit() == leadSuit) following.add(card);
            else if (ruffing && card.getSuit() == trump) ruffs.add(card);
        }

        // Если можно перебить козырем, делаем это минимальным козырем, который выиграет
        if (!following.isEmpty() && !ruffs.isEmpty()) {
            Card bestRuff = cheapestWinner(ruffs, leadCost, trump, context);
            if (bestRuff != null) return bestRuff;
        }

        if (!following.isEmpty()) {
            // Третья рука играет старшей картой, если она перебивает текущую
            Card highest = highest(following);
            if (highest.getCost() > leadCost) {
                // Если партнёр (четвёртая рука) ещё не ходил и уже выигрывает — не перебиваем
                if (position == 2 && partnerAlreadyWinning(context, leadSuit, leadCost, trump)) {
                    return lowest(following);
                }
                // Перебиваем минимальной выигрывающей картой, экономя старшие
                Card cheapest = cheapestWinner(following, leadCost, leadSuit, context);
                return cheapest != null ? cheapest : highest;
            }
            return lowest(following);
        }

        // Нет масти захода: сбрасываем ненужную карту или козырим
        return discard(context, legal, leadSuit, trump, weAreDeclarer, weDefend);
    }

    /** Четвёртая рука: выиграть минимальной картой, иначе сбросить. */
    private static Card chooseFourthHand(BotContext context, List<Card> legal, int leadSuit,
            int trump, boolean weAreDeclarer, boolean weDefend) {
        Trick trick = context.currentTrick();
        int winner = trick.getWinner(trump);
        boolean partnerWinning = winner >= 0 && context.seat() != null
                && winner % 2 == context.seat().ordinal() % 2;
        Card winningCard = winner >= 0 ? trick.getCardByIndex(winner) : null;
        int winningCost = winningCard == null ? 0 : winningCard.getCost();
        int winningSuit = winningCard == null ? -1 : winningCard.getSuit();

        if (partnerWinning) {
            return discard(context, legal, leadSuit, trump, weAreDeclarer, weDefend);
        }

        List<Card> following = new ArrayList<>();
        List<Card> ruffs = new ArrayList<>();
        for (Card card : legal) {
            if (card.getSuit() == leadSuit) following.add(card);
            else if (trump >= 0 && card.getSuit() == trump) ruffs.add(card);
        }

        if (winningSuit == trump) {
            // Козырь уже в игре: перебить можно только старшим козырем
            Card winnerRuff = cheapestWinner(ruffs, winningCost, trump, context);
            return winnerRuff != null ? winnerRuff : discard(context, legal, leadSuit, trump, weAreDeclarer, weDefend);
        }
        if (!ruffs.isEmpty()) {
            return cheapestWinner(ruffs, winningCost, trump, context);
        }
        if (!following.isEmpty()) {
            Card winnerCard = cheapestWinner(following, winningCost, leadSuit, context);
            return winnerCard != null ? winnerCard : lowest(following);
        }
        return discard(context, legal, leadSuit, trump, weAreDeclarer, weDefend);
    }

    /** Сброс карты, когда взятку выиграть нельзя или её уже выигрывает партнёр. */
    private static Card discard(BotContext context, List<Card> legal, int leadSuit,
            int trump, boolean weAreDeclarer, boolean weDefend) {
        List<Card> nonTrump = new ArrayList<>();
        for (Card card : legal) {
            if (trump < 0 || card.getSuit() != trump) nonTrump.add(card);
        }
        List<Card> pool = nonTrump.isEmpty() ? legal : nonTrump;
        pool.sort(Comparator.comparingInt(CardPlay::discardCost));
        return pool.get(0);
    }

    private static int discardCost(Card card) {
        int cost = card.getCost();
        // Дамы и короли без туза опаснее отдать, чем младшие карты
        if (cost == 12) return 11;
        if (cost == 13) return 12;
        if (cost == 14) return 14;
        return cost;
    }

    private static Card cheapestWinner(List<Card> cards, int targetCost, int suit, BotContext context) {
        Card best = null;
        for (Card card : cards) {
            if (card.getCost() > targetCost && (best == null || card.getCost() < best.getCost())) {
                best = card;
            }
        }
        return best;
    }

    /** Уже выигрывает ли партнёр (первая или вторая рука) текущую взятку? */
    private static boolean partnerAlreadyWinning(BotContext context, int leadSuit,
            int leadCost, int trump) {
        Trick trick = context.currentTrick();
        int winner = trick.getWinner(trump);
        if (winner < 0) return false;
        if (context.seat() == null || winner % 2 != context.seat().ordinal() % 2) return false;
        Card winning = trick.getCardByIndex(winner);
        return winning.getSuit() == leadSuit && winning.getCost() > leadCost;
    }

    private static int trickPosition(Trick trick, int seat) {
        int offset = (seat - trick.getFirst() + 4) % 4;
        return offset;
    }

    private static Card highest(List<Card> cards) {
        return cards.stream().max(Comparator.comparingInt(Card::getCost)).orElseThrow();
    }

    private static Card lowest(List<Card> cards) {
        return cards.stream().min(Comparator.comparingInt(Card::getCost)).orElseThrow();
    }

    private static boolean hasSuit(List<Card> hand, int suit) {
        for (Card card : hand) {
            if (card.getSuit() == suit) return true;
        }
        return false;
    }

    private static int suitLength(List<Card> hand, int suit) {
        int count = 0;
        for (Card card : hand) {
            if (card.getSuit() == suit) count++;
        }
        return count;
    }

    private static int trumpLength(BotContext context) {
        return context.trump() < 0 ? 0 : suitLength(context.hand(), context.trump());
    }

    /** Сколько карт старше {@code cost} в масти {@code suit} ещё не сыграно и не в нашей руке. */
    private static int unseenHigherCards(BotContext context, int suit, int cost) {
        int count = 0;
        for (int rank = cost + 1; rank <= 14; rank++) {
            boolean played = false;
            for (Card card : context.playedCards()) {
                if (card.getSuit() == suit && card.getCost() == rank) {
                    played = true;
                    break;
                }
            }
            if (played) continue;
            for (Card card : context.hand()) {
                if (card.getSuit() == suit && card.getCost() == rank) {
                    played = true;
                    break;
                }
            }
            if (!played) count++;
        }
        return count;
    }
}
