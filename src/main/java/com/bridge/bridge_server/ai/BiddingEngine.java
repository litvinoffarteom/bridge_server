package com.bridge.bridge_server.ai;

import java.util.ArrayList;
import java.util.List;

import com.bridge.bridge_server.common.bid.BridgeBid;
import com.bridge.bridge_server.common.bid.BridgeBidContract;
import com.bridge.bridge_server.common.bid.BridgeDouble;
import com.bridge.bridge_server.common.bid.BridgePass;

/**
 * Общая логика торговли для SAYC и Precision: описание заявок, приоритеты и выбор
 * допустимого контракта по оценке руки.
 *
 * <p>Обе системы строят полную последовательность торговли: открытие, ответ,
 * ребид открывающего, дальнейшее соглашение по масти/бескозырке, контры и реконтры.
 * Различия между системами задаются параметрами и правилами открытия
 * ({@link SaycBidding} и {@link PrecisionBidding}).
 */
abstract class BiddingEngine implements BiddingStrategy {

    /** Индекс места, сделавшего последнюю заявку (или -1). */
    static int lastBidderIndex(BotContext context) {
        int index = context.auction().lastCallIndex();
        if (index < 0) return -1;
        return (context.auction().getFirst() + index) % 4;
    }

    /** Индекс места, впервые назвавшего масть текущего контракта (или -1). */
    static int contractOwnerIndex(BotContext context) {
        BridgeBidContract contract = context.auction().lastContract();
        if (contract == null) return -1;
        int winnerParity = ((context.auction().lastContractIndex() + context.auction().getFirst()) % 4) % 2;
        List<BridgeBid> bids = context.auction().getBids();
        for (int i = 0; i < bids.size(); i++) {
            if (bids.get(i) instanceof BridgeBidContract c && c.getSuit() == contract.getSuit()) {
                int seat = (context.auction().getFirst() + i) % 4;
                if (seat % 2 == winnerParity) return seat;
            }
        }
        return -1;
    }

    /** Индекс первого контракта, названного указанной парой (или -1). */
    static int firstContractIndex(BotContext context, int pairParity) {
        List<BridgeBid> bids = context.auction().getBids();
        for (int i = 0; i < bids.size(); i++) {
            if (bids.get(i) instanceof BridgeBidContract
                    && ((context.auction().getFirst() + i) % 4) % 2 == pairParity) {
                return i;
            }
        }
        return -1;
    }

    /** Индекс первого паса в торговле (или -1). */
    static int firstPassIndex(BotContext context) {
        List<BridgeBid> bids = context.auction().getBids();
        for (int i = 0; i < bids.size(); i++) {
            if (bids.get(i).isPass()) return i;
        }
        return -1;
    }

    /** Индекс первого паса указанного места в торговле (или -1). */
    static int firstPassIndex(BotContext context, int seat) {
        List<BridgeBid> bids = context.auction().getBids();
        for (int i = 0; i < bids.size(); i++) {
            if (bids.get(i).isPass() && (context.auction().getFirst() + i) % 4 == seat) return i;
        }
        return -1;
    }

    /** Индекс последней заявки указанного места (или -1). */
    static int lastBidIndex(BotContext context, int seat) {
        List<BridgeBid> bids = context.auction().getBids();
        for (int i = bids.size() - 1; i >= 0; i--) {
            if ((context.auction().getFirst() + i) % 4 == seat) return i;
        }
        return -1;
    }

    /** Заявки, сделанные указанной парой. */
    static List<BridgeBidContract> pairContracts(BotContext context, int pairParity) {
        List<BridgeBidContract> result = new ArrayList<>();
        List<BridgeBid> bids = context.auction().getBids();
        for (int i = 0; i < bids.size(); i++) {
            if (bids.get(i) instanceof BridgeBidContract contract
                    && ((context.auction().getFirst() + i) % 4) % 2 == pairParity) {
                result.add(contract);
            }
        }
        return result;
    }

    /** Все допустимые контракты в порядке возрастания. */
    static List<BridgeBidContract> legalContracts(BotContext context) {
        List<BridgeBidContract> result = new ArrayList<>();
        for (BridgeBid bid : context.legalBids()) {
            if (bid instanceof BridgeBidContract contract) result.add(contract);
        }
        return result;
    }

    /** Выбрать минимальный допустимый контракт не ниже {@code minLevel}. */
    static BridgeBidContract lowestLegal(BotContext context, int minLevel, int maxLevel) {
        for (BridgeBidContract contract : legalContracts(context)) {
            if (contract.getLevel() >= minLevel && contract.getLevel() <= maxLevel) return contract;
        }
        return null;
    }

    /** Выбрать минимальный допустимый контракт в указанной масти. */
    static BridgeBidContract lowestInSuit(BotContext context, int suit) {
        for (BridgeBidContract contract : legalContracts(context)) {
            if (contract.getSuit() == suit) return contract;
        }
        return null;
    }

    /** Выбрать минимальный допустимый контракт в одной из мастей. */
    static BridgeBidContract lowestInSuits(BotContext context, int... suits) {
        for (BridgeBidContract contract : legalContracts(context)) {
            for (int suit : suits) {
                if (contract.getSuit() == suit) return contract;
            }
        }
        return null;
    }

    /** Выбрать минимальный допустимый бескозырный контракт. */
    static BridgeBidContract lowestNoTrump(BotContext context) {
        return lowestInSuit(context, 4);
    }

    /** Выбрать контракт с минимальным уровнем, соответствующим предикату. */
    static BridgeBidContract lowestMatching(BotContext context, java.util.function.Predicate<BridgeBidContract> filter) {
        for (BridgeBidContract contract : legalContracts(context)) {
            if (filter.test(contract)) return contract;
        }
        return null;
    }

    /** Защита: всегда возвращает допустимую заявку, даже если ветка стратегии не сработала. */
    static BridgeBid safeFallback(BotContext context, HandEvaluation hand) {
        BridgeBidContract last = context.auction().lastContract();
        if (last == null) return new BridgePass();
        int myParity = context.seatIndex() % 2;
        int owner = contractOwnerIndex(context);
        boolean opponentsContract = owner >= 0 && owner % 2 != myParity;

        if (opponentsContract && context.auction().canBid(new BridgeDouble())
                && last.getLevel() >= 4 && hand.hcp() >= 8) {
            return new BridgeDouble();
        }
        return new BridgePass();
    }

    /** Оценка силы руки в очках для сравнения уровней контракта. */
    static int strength(HandEvaluation hand, int trump) {
        return hand.hcp() + (trump >= 0 ? hand.distributionPoints() : 0);
    }

    /** Ожидаемое число взяток пары по собственной и партнёрской руке. */
    static int expectedTricks(BotContext context, HandEvaluation hand, int trump) {
        int myTricks = hand.estimatedTricks(trump);
        int partnerTricks = partnerExpectedTricks(context, trump);
        return myTricks + partnerTricks;
    }

    /** Ожидаемое число взяток пары противника по их заявкам и нашим картам. */
    static int opponentExpectedTricks(BotContext context, HandEvaluation hand, int trump) {
        int myDefensiveTricks = hand.estimatedTricks(-1);
        int partnerDefensiveTricks = 0;
        if (context.seat() != null) {
            int partner = (context.seat().ordinal() + 2) % 4;
            List<BridgeBidContract> opponentContracts = pairContracts(context, 1 - context.seat().ordinal() % 2);
            int highest = 0;
            for (BridgeBidContract contract : opponentContracts) {
                highest = Math.max(highest, contract.getLevel());
            }
            // Партнёр не делал заявок: оцениваем его по отсутствию заявок и силе нашей руки
            if (firstContractIndex(context, partner % 2) < 0) {
                partnerDefensiveTricks = Math.max(0, (20 - hand.hcp()) / 5);
            } else {
                partnerDefensiveTricks = Math.max(0, highest - 1);
            }
        }
        return Math.max(0, 13 - myDefensiveTricks - partnerDefensiveTricks);
    }

    /** Оценка взяток партнёра по его заявкам (без подглядывания в его руку). */
    static int partnerExpectedTricks(BotContext context, int trump) {
        if (context.seat() == null) return 0;
        int partner = (context.seat().ordinal() + 2) % 4;
        List<BridgeBidContract> contracts = pairContracts(context, partner % 2);
        if (contracts.isEmpty()) return 0;

        int maxLevel = 0;
        int ntLevel = 0;
        int suitLevel = 0;
        for (BridgeBidContract contract : contracts) {
            maxLevel = Math.max(maxLevel, contract.getLevel());
            if (contract.getSuit() == 4) ntLevel = Math.max(ntLevel, contract.getLevel());
            else suitLevel = Math.max(suitLevel, contract.getLevel());
        }
        int level = trump == 4 ? ntLevel : suitLevel;
        if (level == 0) level = maxLevel;
        return Math.max(0, level + 5 - 6);
    }

    /** Максимальный уровень, на который имеет смысл подниматься с этой рукой. */
    static int maxSafeLevel(BotContext context, HandEvaluation hand, int trump) {
        int tricks = expectedTricks(context, hand, trump);
        return Math.max(1, Math.min(7, tricks - 6));
    }
}
