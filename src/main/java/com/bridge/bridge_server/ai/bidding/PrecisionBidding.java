package com.bridge.bridge_server.ai.bidding;

import java.util.ArrayList;
import java.util.List;

import com.bridge.bridge_server.ai.bot.BotContext;
import com.bridge.bridge_server.ai.hand.HandEvaluation;
import com.bridge.bridge_server.common.bid.BridgeBid;
import com.bridge.bridge_server.common.bid.BridgeBidContract;
import com.bridge.bridge_server.common.bid.BridgeDouble;
import com.bridge.bridge_server.common.bid.BridgePass;
import com.bridge.bridge_server.common.bid.BridgeRedouble;

/**
 * Система торговли Precision Club по книге MG Precision Handbook (Greg Earnest, 2008).
 *
 * <ul>
 *   <li>1♣ = 16+ HCP, искусственная и форсирующая (кроме сбалансированных 20-21).</li>
 *   <li>1-2 места: 1♦ = сбалансированные 13-15 HCP либо 11-15 и 4+ бубны;
 *       1NT = 10-12 HCP сбалансированная без 5-карточной старшей масти.</li>
 *   <li>3-4 места: 1♦ = 11-15 и 4+ бубны (натуральная, без сбалансированных рук);
 *       1NT = 12-15 HCP сбалансированная без 5-карточной старшей масти.</li>
 *   <li>1♥/1♠ = 11-15 HCP и 5+ карт; 2♣ = 11-15 HCP и 5+ треф (при 5 трефах — боковая
 *       4-карточная старшая масть); 2♦ = 11-15 HCP, трёхцветная с короткими бубнами
 *       (4414, 4315, 3415, 4405).</li>
 *   <li>2♥/2♠ = 5-10 HCP, 6 карт и 2 из топ-4 фигур; 2NT = 20-21 HCP сбалансированная;
 *       3x = блок 0-9 HCP с 7+ картами; 3NT = 9-11 HCP и солидный 7+ минор;
 *       4x = блок 0-9 HCP с 8+ картами.</li>
 *   <li>Ответы на 1♣: 1♦ = 0-7 (негативный), 1♥ = 8+ и 5+ пик (трансфер),
 *       1♠ = 8+ и 5+ червей (трансфер), 1NT = 8-10 сбалансированная,
 *       2♣/2♦ = 8+ и 5+ карт, 2♥/2♠ = 8+ и 4-карточная масть с 5+ минором (канапе),
 *       2NT = 11-13 сбалансированная, 3♣/3♦ = 8-11 (или 12+ с 0-3 контролями) 4441,
 *       3♥ = 12+ и 4441 с 4+ контролями, 3♠ = 9+ и солидный 6+ минор,
 *       3NT = 14-15 сбалансированная.</li>
 *   <li>Дальнейшая торговля: ребиды открывающего по книге, согласование масти,
 *       бескозырка, гейм/слэм по числу взяток, контры и реконтры.</li>
 * </ul>
 */
public final class PrecisionBidding extends BiddingEngine {

    @Override
    public BiddingSystem system() {
        return BiddingSystem.PRECISION;
    }

    @Override
    public BridgeBid chooseBid(BotContext context) {
        HandEvaluation hand = HandEvaluation.of(context.hand());
        List<BridgeBid> bids = context.auction().getBids();
        int seat = context.seatIndex();
        int partner = (seat + 2) % 4;
        int myParity = seat % 2;
        int owner = contractOwnerIndex(context);
        boolean partnerOwns = owner >= 0 && owner % 2 == myParity;
        boolean weBid = firstContractIndex(context, myParity) >= 0;
        boolean theyBid = firstContractIndex(context, 1 - myParity) >= 0;
        BridgeBidContract lastContract = context.auction().lastContract();
        BridgeBid lastCall = context.auction().lastCall();

        BridgeBid doubleOrRedouble = considerDouble(context, hand, lastContract, lastCall, owner, myParity);
        if (doubleOrRedouble != null) return doubleOrRedouble;

        if (lastContract == null) {
            return opening(context, hand, bids, partner);
        }

        // Первый ответ на открытие партнёра.
        if (partnerOwns && firstPassIndex(context, partner) < 0
                && lastBidIndex(context, partner) == context.auction().lastContractIndex()
                && bids.size() - context.auction().lastContractIndex() <= 2) {
            BridgeBid response = respondToPartner(context, hand, lastContract, partner);
            if (response != null) return response;
        }

        // Ребид открывающего после ответа партнёра.
        if (partnerOwns && firstPassIndex(context, partner) < 0
                && lastBidIndex(context, seat) == firstContractIndex(context, myParity)
                && lastBidIndex(context, partner) > lastBidIndex(context, seat)) {
            BridgeBid rebid = openerRebid(context, hand, lastContract, partner);
            if (rebid != null) return rebid;
        }

        if (partnerOwns) {
            BridgeBid raise = continueOwnAuction(context, hand, lastContract);
            if (raise != null) return raise;
        }

        if (theyBid) {
            BridgeBid competitive = competitiveBid(context, hand, lastContract, weBid);
            if (competitive != null) return competitive;
        }

        return new BridgePass();
    }

    private BridgeBid considerDouble(BotContext context, HandEvaluation hand,
            BridgeBidContract lastContract, BridgeBid lastCall, int owner, int myParity) {
        if (lastCall instanceof BridgeDouble && owner >= 0 && owner % 2 == myParity
                && context.auction().canBid(new BridgeRedouble())) {
            int trump = lastContract.getSuit();
            int tricks = expectedTricks(context, hand, trump == 4 ? 4 : trump);
            if (hand.hcp() >= 16 && tricks >= lastContract.getLevel() + 7) {
                return new BridgeRedouble();
            }
            return new BridgePass();
        }
        if (context.auction().canBid(new BridgeDouble()) && owner >= 0 && owner % 2 != myParity) {
            int level = lastContract.getLevel();
            int trump = lastContract.getSuit();
            int opponentTricks = opponentExpectedTricks(context, hand, trump == 4 ? 4 : trump);
            if (opponentTricks <= level + 4 && hand.hcp() >= 8
                    && (level >= 3 || hand.hcp() >= 14)) return new BridgeDouble();
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Открытия
    // ------------------------------------------------------------------

    private BridgeBid opening(BotContext context, HandEvaluation hand, List<BridgeBid> bids, int partner) {
        int hcp = hand.hcp();
        int c = hand.length(0);
        int d = hand.length(1);
        int h = hand.length(2);
        int s = hand.length(3);
        boolean balanced = isBalanced(hand);
        int position = context.seatIndex() >= 0
                ? (context.seatIndex() - context.auction().getFirst() + 4) % 4 : 0;
        boolean thirdOrFourth = position >= 2;
        boolean fourth = position == 3;

        // 1C: 16+ любой формы, кроме сбалансированных 20-21 (они открываются 2NT)
        if (hcp >= 16 && !(balanced && hcp >= 20 && hcp <= 21)) {
            return firstLegal(context, new BridgeBidContract(1, 0));
        }
        // 2NT: 20-21 сбалансированная (может иметь 5-карточную старшую масть)
        if (balanced && hcp >= 20 && hcp <= 21) {
            return firstLegal(context, new BridgeBidContract(2, 4));
        }
        // 1NT: 10-12 (1-2 места) или 12-15 (3-4 места), без 5-карточной старшей масти
        if (balanced && !fiveCardMajor(hand)
                && (thirdOrFourth ? hcp >= 12 && hcp <= 15 : hcp >= 10 && hcp <= 12)) {
            return firstLegal(context, new BridgeBidContract(1, 4));
        }
        // 1H / 1S: 11-15 HCP и 5+ карт (сначала более длинная масть)
        if (hcp >= 11 && hcp <= 15) {
            if (s >= 5 && s >= h) return firstLegal(context, new BridgeBidContract(1, 3));
            if (h >= 5) return firstLegal(context, new BridgeBidContract(1, 2));
        }
        // 1D: 1-2 места — сбалансированные 13-15 либо 11-15 и 4+ бубны;
        //     3-4 места — только натуральные 11-15 и 4+ бубны (несбалансированные)
        if (thirdOrFourth) {
            if (!balanced && hcp >= 11 && hcp <= 15 && d >= 4) {
                return firstLegal(context, new BridgeBidContract(1, 1));
            }
        } else if ((balanced && hcp >= 13 && hcp <= 15)
                || (!balanced && hcp >= 11 && hcp <= 15 && d >= 4)) {
            return firstLegal(context, new BridgeBidContract(1, 1));
        }
        // 2D: 11-15, трёхцветная с короткими бубнами
        if (hcp >= 11 && hcp <= 15 && isThreeSuitedShortDiamonds(hand)) {
            return firstLegal(context, new BridgeBidContract(2, 1));
        }
        // 2C: 11-15 HCP и 5+ треф
        if (hcp >= 11 && hcp <= 15 && c >= 5) {
            return firstLegal(context, new BridgeBidContract(2, 0));
        }
        // 2H / 2S: 5-10 HCP, 6 карт и 2 из топ-4 фигур (в 4-й позиции 8-12)
        int weakMin = fourth ? 8 : 5;
        int weakMax = fourth ? 12 : 10;
        if (hcp >= weakMin && hcp <= weakMax) {
            if (h >= 6 && hand.highHonors(2) >= 2 && h >= s) {
                return firstLegal(context, new BridgeBidContract(2, 2));
            }
            if (s >= 6 && hand.highHonors(3) >= 2) {
                return firstLegal(context, new BridgeBidContract(2, 3));
            }
        }
        // 3NT: 9-11 HCP, солидный 7+ минор без фигур вне масти
        if (hcp >= 9 && hcp <= 11) {
            if (c >= 7 && hand.highHonors(0) >= 3 && hand.suitHcp(0) == hcp) {
                return firstLegal(context, new BridgeBidContract(3, 4));
            }
            if (d >= 7 && hand.highHonors(1) >= 3 && hand.suitHcp(1) == hcp) {
                return firstLegal(context, new BridgeBidContract(3, 4));
            }
        }
        // Блоки: 3x (7+ карт) и 4x (8+ карт) при 0-9 HCP
        if (hcp <= 9) {
            int longest = hand.longestSuit();
            int longestLen = hand.length(longest);
            if (longestLen >= 8) {
                return firstLegal(context, new BridgeBidContract(4, longest));
            }
            if (longestLen >= 7) {
                return firstLegal(context, new BridgeBidContract(3, longest));
            }
        }
        return new BridgePass();
    }

    // ------------------------------------------------------------------
    // Первые ответы на открытия
    // ------------------------------------------------------------------

    private BridgeBid respondToPartner(BotContext context, HandEvaluation hand,
            BridgeBidContract opening, int partner) {
        int level = opening.getLevel();
        int suit = opening.getSuit();
        if (level == 1 && suit == 0) return respondToOneClub(context, hand);
        if (level == 1 && suit == 1) return respondToOneDiamond(context, hand);
        if (level == 1 && suit == 4) return respondToOneNoTrump(context, hand);
        if (level == 1) return respondToOneMajor(context, hand, suit);
        if (level == 2 && suit == 0) return respondToTwoClubs(context, hand);
        if (level == 2 && suit == 1) return respondToTwoDiamonds(context, hand);
        if (level == 2 && (suit == 2 || suit == 3)) return respondToWeakTwo(context, hand, suit);
        if (level == 2 && suit == 4) return respondToTwoNoTrump(context, hand);
        return null;
    }

    /** Ответы на искусственную 1♣ (16+). */
    private BridgeBid respondToOneClub(BotContext context, HandEvaluation hand) {
        int hcp = hand.hcp();
        int c = hand.length(0);
        int d = hand.length(1);
        int h = hand.length(2);
        int s = hand.length(3);
        boolean balanced = isBalanced(hand);
        boolean fiveMajor = fiveCardMajor(hand);
        int minorLen = Math.max(c, d);

        // 3NT: 14-15 сбалансированная без 5-карточной старшей масти
        if (balanced && hcp >= 14 && hcp <= 15 && !fiveMajor) {
            return firstLegal(context, new BridgeBidContract(3, 4));
        }
        // 2NT: 11-13 сбалансированная без 5-карточной старшей масти
        if (balanced && hcp >= 11 && hcp <= 13 && !fiveMajor) {
            return firstLegal(context, new BridgeBidContract(2, 4));
        }
        // 4441: 12+ с 4+ контролями — 3H; иначе 8+ — 3C/3D (цвет синглтона)
        if (is4441(hand)) {
            if (hcp >= 12 && hand.controls() >= 4) {
                return firstLegal(context, new BridgeBidContract(3, 2));
            }
            if (hcp >= 8) {
                int singleton = singletonSuit(hand);
                boolean black = singleton == 0 || singleton == 3;
                return firstLegal(context, new BridgeBidContract(3, black ? 0 : 1));
            }
        }
        // Позитивные трансферы: 1H = 5+ пик, 1S = 5+ червей
        if (hcp >= 8 && s >= 5) return firstLegal(context, new BridgeBidContract(1, 2));
        if (hcp >= 8 && h >= 5) return firstLegal(context, new BridgeBidContract(1, 3));
        // Канапе: 4-карточная старшая масть и 5+ минор
        if (hcp >= 8 && s == 4 && minorLen >= 5) return firstLegal(context, new BridgeBidContract(2, 3));
        if (hcp >= 8 && h == 4 && minorLen >= 5) return firstLegal(context, new BridgeBidContract(2, 2));
        // 3S: 9+ и солидный 6+ минор
        if (hcp >= 9 && c >= 6 && hand.highHonors(0) >= 3) return firstLegal(context, new BridgeBidContract(3, 3));
        if (hcp >= 9 && d >= 6 && hand.highHonors(1) >= 3) return firstLegal(context, new BridgeBidContract(3, 3));
        // Позитивные минорные ответы
        if (hcp >= 8 && c >= 5) return firstLegal(context, new BridgeBidContract(2, 0));
        if (hcp >= 8 && d >= 5) return firstLegal(context, new BridgeBidContract(2, 1));
        // 1NT: 8-10 сбалансированная без 5-карточной старшей масти
        if (balanced && hcp >= 8 && hcp <= 10) return firstLegal(context, new BridgeBidContract(1, 4));
        // 1D: 0-7 негативный
        return firstLegal(context, new BridgeBidContract(1, 1));
    }

    /** Ответы на 1♦ (сбалансированные 13-15 либо натуральные бубны). */
    private BridgeBid respondToOneDiamond(BotContext context, HandEvaluation hand) {
        int hcp = hand.hcp();
        int c = hand.length(0);
        int d = hand.length(1);
        int h = hand.length(2);
        int s = hand.length(3);
        boolean balanced = isBalanced(hand);
        boolean fourMajor = h >= 4 || s >= 4;

        // Слабые распределительные заявки (0-9)
        if (hcp <= 9 && s >= 5 && h >= 5) return firstLegal(context, new BridgeBidContract(2, 2));
        if (hcp <= 9 && s >= 6 && h < 5) return firstLegal(context, new BridgeBidContract(2, 3));
        if (hcp <= 9 && c >= 6) return firstLegal(context, new BridgeBidContract(3, 0));
        if (hcp <= 9 && d >= 5 && !balanced) return firstLegal(context, new BridgeBidContract(3, 1));
        // 3NT: 14-17 сбалансированная без 4-карточной старшей масти
        if (balanced && hcp >= 14 && hcp <= 17 && !fourMajor) {
            return firstLegal(context, new BridgeBidContract(3, 4));
        }
        // 2NT: 11-13 сбалансированная без 4-карточной старшей масти
        if (balanced && hcp >= 11 && hcp <= 13 && !fourMajor) {
            return firstLegal(context, new BridgeBidContract(2, 4));
        }
        // 1M: 6+ и 4+ карты
        if (hcp >= 6) {
            if (s >= 4 && s > h) return firstLegal(context, new BridgeBidContract(1, 3));
            if (h >= 4) return firstLegal(context, new BridgeBidContract(1, 2));
            if (s >= 4) return firstLegal(context, new BridgeBidContract(1, 3));
        }
        // Сплinter: 13+ и 5+ бубен (без 4-карточной старшей масти)
        if (hcp >= 13 && d >= 5 && !fourMajor) {
            int shortSuit = singletonSuit(hand);
            if (shortSuit >= 0 && shortSuit != 1) {
                int lvl = shortSuit == 0 ? 4 : 3;
                return firstLegal(context, new BridgeBidContract(lvl, shortSuit));
            }
        }
        // 2C/2D: 10+ и 5+ карт без 4-карточной старшей масти
        if (hcp >= 10 && !fourMajor) {
            if (c >= 5 && c >= d) return firstLegal(context, new BridgeBidContract(2, 0));
            if (d >= 5) return firstLegal(context, new BridgeBidContract(2, 1));
        }
        // 1NT: 7-10 без 4-карточной старшей масти
        if (hcp >= 7 && hcp <= 10 && !fourMajor) return firstLegal(context, new BridgeBidContract(1, 4));
        return new BridgePass();
    }

    /** Ответы на 1NT (10-12 или 12-15 HCP). */
    private BridgeBid respondToOneNoTrump(BotContext context, HandEvaluation hand) {
        int hcp = hand.hcp();
        int h = hand.length(2);
        int s = hand.length(3);
        boolean balanced = isBalanced(hand);

        // Гейм: 13+ с 5-карточной старшей мастью или 14+ сбалансированная
        if (hcp >= 13 && s >= 5) return firstLegal(context, new BridgeBidContract(3, 3));
        if (hcp >= 13 && h >= 5) return firstLegal(context, new BridgeBidContract(3, 2));
        if (balanced && hcp >= 14) return firstLegal(context, new BridgeBidContract(3, 4));
        // 2NT: инвит к 3NT (11-13)
        if (balanced && hcp >= 11 && hcp <= 13) return firstLegal(context, new BridgeBidContract(2, 4));
        return new BridgePass();
    }

    /** Ответы на 1♥/1♠ (11-15 HCP и 5+ карт). */
    private BridgeBid respondToOneMajor(BotContext context, HandEvaluation hand, int M) {
        int hcp = hand.hcp();
        int c = hand.length(0);
        int d = hand.length(1);
        int h = hand.length(2);
        int s = hand.length(3);
        boolean balanced = isBalanced(hand);
        int support = hand.length(M);

        // Сплinter: 12+ и 4+ поддержка
        if (hcp >= 12 && support >= 4) {
            int shortSuit = singletonSuit(hand);
            if (shortSuit >= 0 && shortSuit != M) {
                int lvl = shortSuit == 0 ? 4 : 3;
                return firstLegal(context, new BridgeBidContract(lvl, shortSuit));
            }
        }
        // 3NT: 13-16 сбалансированная с 3-карточной поддержкой
        if (balanced && hcp >= 13 && hcp <= 16 && support >= 3) {
            return firstLegal(context, new BridgeBidContract(3, 4));
        }
        // Подъём масти: 10-12 (двойной подъём) и 6-9 (одинарный)
        if (support >= 3 && hcp >= 10 && hcp <= 12) return firstLegal(context, new BridgeBidContract(3, M));
        if (support >= 3 && hcp >= 6 && hcp <= 9) return firstLegal(context, new BridgeBidContract(2, M));
        if (support >= 4 && hcp >= 13) return firstLegal(context, new BridgeBidContract(4, M));
        // 2NT: 11-13 сбалансированная
        if (balanced && hcp >= 11 && hcp <= 13) return firstLegal(context, new BridgeBidContract(2, 4));
        // 1S над 1H: 4+ пик и 6+
        if (M == 2 && s >= 4 && hcp >= 6) return firstLegal(context, new BridgeBidContract(1, 3));
        // Новая масть на 2-м уровне: 10+
        if (hcp >= 10) {
            if (M == 3 && h >= 5) return firstLegal(context, new BridgeBidContract(2, 2));
            if (d >= 5) return firstLegal(context, new BridgeBidContract(2, 1));
            if (c >= 4) return firstLegal(context, new BridgeBidContract(2, 0));
        }
        // 1NT: 6-9 без поддержки
        if (hcp >= 6 && hcp <= 9) return firstLegal(context, new BridgeBidContract(1, 4));
        return new BridgePass();
    }

    /** Ответы на 2♣ (11-15 и 5+ треф). */
    private BridgeBid respondToTwoClubs(BotContext context, HandEvaluation hand) {
        int hcp = hand.hcp();
        int c = hand.length(0);
        int d = hand.length(1);
        int h = hand.length(2);
        int s = hand.length(3);

        if (hcp >= 10 && hcp <= 13 && c >= 3) return firstLegal(context, new BridgeBidContract(3, 0));
        if (hcp >= 10 && hcp <= 13 && d >= 5 && c == 2) return firstLegal(context, new BridgeBidContract(3, 1));
        if (hcp <= 9 && c >= 3) return firstLegal(context, new BridgeBidContract(2, 4));
        if (hcp >= 7 && hcp <= 11 && s >= 5 && s >= h) return firstLegal(context, new BridgeBidContract(2, 3));
        if (hcp >= 7 && hcp <= 11 && h >= 5) return firstLegal(context, new BridgeBidContract(2, 2));
        // 2D: 10+ искусственный вопрос о 4-карточной старшей масти
        if (hcp >= 10) return firstLegal(context, new BridgeBidContract(2, 1));
        return new BridgePass();
    }

    /** Ответы на 2♦ (11-15, трёхцветная с короткими бубнами). */
    private BridgeBid respondToTwoDiamonds(BotContext context, HandEvaluation hand) {
        int hcp = hand.hcp();
        int c = hand.length(0);
        int d = hand.length(1);
        int h = hand.length(2);
        int s = hand.length(3);

        if (hcp >= 10 && hcp <= 12 && s >= 5 && s >= h) return firstLegal(context, new BridgeBidContract(3, 3));
        if (hcp >= 10 && hcp <= 12 && h >= 5) return firstLegal(context, new BridgeBidContract(3, 2));
        if (hcp >= 10 && hcp <= 12 && c >= 5 && c >= d) return firstLegal(context, new BridgeBidContract(4, 0));
        if (hcp >= 10 && hcp <= 12 && d >= 5) return firstLegal(context, new BridgeBidContract(3, 1));
        if (hcp <= 9 && s >= 5 && s >= h) return firstLegal(context, new BridgeBidContract(2, 3));
        if (hcp <= 9 && h >= 5) return firstLegal(context, new BridgeBidContract(2, 2));
        if (hcp <= 9 && c >= 5) return firstLegal(context, new BridgeBidContract(3, 0));
        if (hcp >= 10) return firstLegal(context, new BridgeBidContract(2, 4));
        return new BridgePass();
    }

    /** Ответы на слабое открытие 2♥/2♠. */
    private BridgeBid respondToWeakTwo(BotContext context, HandEvaluation hand, int M) {
        int hcp = hand.hcp();
        int support = hand.length(M);
        if (support >= 3 && hcp >= 13) return firstLegal(context, new BridgeBidContract(4, M));
        if (support >= 3 && hcp >= 8) return firstLegal(context, new BridgeBidContract(3, M));
        if (hcp >= 11 && isBalanced(hand) && hand.hasAllStoppers()) {
            return firstLegal(context, new BridgeBidContract(3, 4));
        }
        int longest = hand.longestSuit();
        if (hcp >= 10 && hand.length(longest) >= 5 && longest != M) {
            return firstLegal(context, new BridgeBidContract(3, longest));
        }
        return new BridgePass();
    }

    /** Ответы на 2NT (20-21 сбалансированная). */
    private BridgeBid respondToTwoNoTrump(BotContext context, HandEvaluation hand) {
        int hcp = hand.hcp();
        if (isBalanced(hand) && hcp >= 5) return firstLegal(context, new BridgeBidContract(3, 4));
        int h = hand.length(2);
        int s = hand.length(3);
        if (hcp >= 5 && (h >= 5 || s >= 5)) return firstLegal(context, new BridgeBidContract(3, 4));
        return new BridgePass();
    }

    // ------------------------------------------------------------------
    // Ребиды открывающего
    // ------------------------------------------------------------------

    private BridgeBid openerRebid(BotContext context, HandEvaluation hand,
            BridgeBidContract lastContract, int partner) {
        BridgeBidContract own = firstContract(context, context.seatIndex() % 2);
        if (own == null) return null;
        int hcp = hand.hcp();
        boolean balanced = isBalanced(hand);
        int c = hand.length(0);
        int d = hand.length(1);
        int h = hand.length(2);
        int s = hand.length(3);
        int partnerSuit = partnerSuit(context, partner);

        if (own.getLevel() == 1 && own.getSuit() == 0) {
            return rebidAfterOneClub(context, hand, partner, partnerSuit, hcp, balanced, c, d, h, s);
        }
        if (own.getLevel() == 1 && own.getSuit() == 1) {
            return rebidAfterOneDiamond(context, hand, partner, hcp, balanced, c, d, h, s);
        }
        if (own.getLevel() == 1 && own.getSuit() >= 2) {
            return rebidAfterOneMajor(context, hand, partner, own.getSuit(), hcp, balanced, c, d, h, s);
        }
        if (own.getLevel() == 2) {
            return rebidAfterTwoLevel(context, hand, partner, own, partnerSuit, hcp, balanced);
        }
        return null;
    }

    private BridgeBid rebidAfterOneClub(BotContext context, HandEvaluation hand, int partner,
            int partnerSuit, int hcp, boolean balanced, int c, int d, int h, int s) {
        BridgeBidContract partnerCall = partnerLastContract(context, partner);
        boolean negative = partnerCall.getLevel() == 1 && partnerCall.getSuit() == 1;

        if (negative) {
            // 1C - 1D (0-7)
            if (hcp >= 24 && is4441(hand)) {
                int shortSuit = singletonSuit(hand);
                if (shortSuit >= 0) {
                    int lvl = shortSuit == 0 ? 4 : 3;
                    return firstLegal(context, new BridgeBidContract(lvl, shortSuit));
                }
            }
            if (hcp >= 24 && Math.max(c, d) >= 5) {
                return firstLegal(context, new BridgeBidContract(3, c >= d ? 0 : 1));
            }
            if (hcp >= 22 && balanced && !fiveCardMajor(hand)) {
                return firstLegal(context, new BridgeBidContract(2, 4));
            }
            if (hcp >= 22 && s >= 5 && s >= h) return firstLegal(context, new BridgeBidContract(2, 3));
            if (hcp >= 22 && h >= 5) return firstLegal(context, new BridgeBidContract(2, 2));
            if (hcp >= 16 && hcp <= 19 && balanced && !fiveCardMajor(hand)) {
                return firstLegal(context, new BridgeBidContract(1, 4));
            }
            if (hcp >= 16 && hcp <= 21) {
                if (s >= 5 && s >= h) return firstLegal(context, new BridgeBidContract(1, 3));
                if (h >= 5) return firstLegal(context, new BridgeBidContract(1, 2));
            }
            if (hcp >= 16 && hcp <= 23) {
                if (c >= 5 && c >= d) return firstLegal(context, new BridgeBidContract(2, 0));
                if (d >= 5) return firstLegal(context, new BridgeBidContract(2, 1));
            }
            if (balanced) return firstLegal(context, new BridgeBidContract(1, 4));
            return new BridgePass();
        }

        // Позитивный ответ (8+): поддержка партнёра, своя масть или бескозырка
        if (partnerSuit >= 0 && partnerSuit <= 3 && hand.length(partnerSuit) >= 3) {
            int target = hcp >= 19 ? 4 : 3;
            BridgeBidContract raise = firstLegalContract(context, new BridgeBidContract(target, partnerSuit));
            if (raise != null) return raise;
        }
        if (hcp >= 22 && balanced && hand.hasAllStoppers()) {
            return firstLegal(context, new BridgeBidContract(3, 4));
        }
        if (hcp >= 16 && balanced && hand.hasAllStoppers()) {
            BridgeBidContract nt = firstLegalContract(context, new BridgeBidContract(2, 4));
            if (nt != null) return nt;
        }
        if (s >= 5 && s >= h) return firstLegal(context, new BridgeBidContract(2, 3));
        if (h >= 5) return firstLegal(context, new BridgeBidContract(2, 2));
        if (c >= 5 && c >= d) return firstLegal(context, new BridgeBidContract(2, 0));
        if (d >= 5) return firstLegal(context, new BridgeBidContract(2, 1));
        return firstLegal(context, new BridgeBidContract(1, 4));
    }

    private BridgeBid rebidAfterOneDiamond(BotContext context, HandEvaluation hand, int partner,
            int hcp, boolean balanced, int c, int d, int h, int s) {
        BridgeBidContract pc = partnerLastContract(context, partner);
        int ps = pc.getSuit();
        int pl = pc.getLevel();

        // 1D - 1M
        if (pl == 1 && ps >= 2) {
            if (balanced && hcp >= 13 && hcp <= 15) {
                if (ps == 2 && s == 4) return firstLegal(context, new BridgeBidContract(1, 3));
                if (hand.length(ps) >= 4) {
                    BridgeBidContract raise = firstLegalContract(context, new BridgeBidContract(2, ps));
                    if (raise != null) return raise;
                }
                return firstLegal(context, new BridgeBidContract(1, 4));
            }
            // Несбалансированная рука с бубнами: 6-5/«death hand»/повтор бубен
            if (d >= 6 && hand.length(ps) == 3 && hand.highHonors(1) >= 2) {
                BridgeBidContract nt = firstLegalContract(context, new BridgeBidContract(2, 4));
                if (nt != null) return nt;
            }
            if (d >= 5) return firstLegal(context, new BridgeBidContract(2, 1));
            if (c >= 4) return firstLegal(context, new BridgeBidContract(2, 0));
            return new BridgePass();
        }
        // 1D - 1NT
        if (pl == 1 && ps == 4) {
            if (!balanced && d >= 5) return firstLegal(context, new BridgeBidContract(2, 1));
            if (!balanced && c >= 4) return firstLegal(context, new BridgeBidContract(2, 0));
            return new BridgePass();
        }
        // 1D - 2C
        if (pl == 2 && ps == 0) {
            if (balanced && hcp >= 13 && hcp <= 15) {
                if (hcp >= 15 && d == 4 && s == 3 && h == 3) {
                    return firstLegal(context, new BridgeBidContract(3, 4));
                }
                return firstLegal(context, new BridgeBidContract(2, 4));
            }
            if (s >= 4) return firstLegal(context, new BridgeBidContract(2, 3));
            if (h >= 4) return firstLegal(context, new BridgeBidContract(2, 2));
            if (c >= 4) return firstLegal(context, new BridgeBidContract(3, 0));
            if (d >= 5) return firstLegal(context, new BridgeBidContract(2, 1));
            return new BridgePass();
        }
        // 1D - 2D
        if (pl == 2 && ps == 1) {
            if (balanced && hcp >= 13 && hcp <= 15) return firstLegal(context, new BridgeBidContract(2, 4));
            if (d >= 5) return firstLegal(context, new BridgeBidContract(3, 1));
            return new BridgePass();
        }
        return new BridgePass();
    }

    private BridgeBid rebidAfterOneMajor(BotContext context, HandEvaluation hand, int partner, int M,
            int hcp, boolean balanced, int c, int d, int h, int s) {
        BridgeBidContract pc = partnerLastContract(context, partner);
        int ps = pc.getSuit();
        int pl = pc.getLevel();
        int support = hand.length(M);

        // Партнёр поддержал нашу масть: гейм при максимуме
        if (ps == M && pl >= 2) {
            if (hcp >= 14) return firstLegal(context, new BridgeBidContract(4, M));
            return new BridgePass();
        }
        // Поддержка новой масти партнёра
        if (ps >= 0 && ps <= 3 && ps != M && hand.length(ps) >= 4) {
            BridgeBidContract raise = firstLegalContract(context, new BridgeBidContract(2, ps));
            if (raise != null) return raise;
        }
        // Повтор своей 6-карточной масти
        if (support >= 6) {
            BridgeBidContract rebid = firstLegalContract(context, new BridgeBidContract(2, M));
            if (rebid != null) return rebid;
        }
        // Бескозырка со сбалансированной рукой
        if (balanced) {
            if (hcp >= 15) {
                BridgeBidContract nt = firstLegalContract(context, new BridgeBidContract(2, 4));
                if (nt != null) return nt;
            }
            return firstLegal(context, new BridgeBidContract(1, 4));
        }
        // Вторая масть 4+
        if (c >= 4 && c >= d) return firstLegal(context, new BridgeBidContract(2, 0));
        if (d >= 4) return firstLegal(context, new BridgeBidContract(2, 1));
        return new BridgePass();
    }

    private BridgeBid rebidAfterTwoLevel(BotContext context, HandEvaluation hand, int partner,
            BridgeBidContract own, int partnerSuit, int hcp, boolean balanced) {
        int level = own.getLevel();
        int suit = own.getSuit();

        // Слабые двухуровневые 2H/2S (5-10 HCP)
        if (suit >= 2) {
            if (partnerSuit == suit && hand.length(suit) >= 3) {
                if (hcp >= 8) return firstLegal(context, new BridgeBidContract(4, suit));
                return new BridgePass();
            }
            if (partnerSuit >= 0 && partnerSuit <= 3 && hand.length(partnerSuit) >= 3 && hcp >= 8) {
                BridgeBidContract raise = firstLegalContract(context, new BridgeBidContract(3, partnerSuit));
                if (raise != null) return raise;
            }
            return new BridgePass();
        }
        // 2C / 2D
        if (suit == 0 && partnerSuit == 1) return rebidAfterTwoClubsAsking(context, hand, hcp);
        if (suit == 1 && partnerSuit == 4) return rebidAfterTwoDiamondsAsking(context, hand, hcp);
        if (suit == 0 && partnerSuit == 4) {
            // 2C - 2NT: форсирует 3C
            return firstLegal(context, new BridgeBidContract(3, 0));
        }
        if (suit == 0 && partnerSuit == 0) {
            // 2C - 3C (инвит)
            if (hcp >= 14) {
                if (balanced && hand.hasAllStoppers()) return firstLegal(context, new BridgeBidContract(3, 4));
                return firstLegal(context, new BridgeBidContract(5, 0));
            }
            return new BridgePass();
        }
        if (partnerSuit >= 0 && partnerSuit <= 3 && hand.length(partnerSuit) >= 3) {
            BridgeBidContract raise = firstLegalContract(context, new BridgeBidContract(level + 1, partnerSuit));
            if (raise != null) return raise;
        }
        if (hcp >= 14 && hand.hasAllStoppers()) {
            BridgeBidContract nt = firstLegalContract(context, new BridgeBidContract(3, 4));
            if (nt != null) return nt;
        }
        if (hand.length(suit) >= 6) {
            BridgeBidContract rebid = firstLegalContract(context, new BridgeBidContract(level + 1, suit));
            if (rebid != null) return rebid;
        }
        return new BridgePass();
    }

    /** Ребид открывающего 2♣ после вопроса 2♦ (10+). */
    private BridgeBid rebidAfterTwoClubsAsking(BotContext context, HandEvaluation hand, int hcp) {
        int c = hand.length(0);
        int d = hand.length(1);
        int h = hand.length(2);
        int s = hand.length(3);
        if (h >= 4) return firstLegal(context, new BridgeBidContract(2, 2));
        if (s >= 4) return firstLegal(context, new BridgeBidContract(2, 3));
        if (d >= 5 && c > d) return firstLegal(context, new BridgeBidContract(3, 1));
        if (hcp >= 13) return firstLegal(context, new BridgeBidContract(3, 0));
        return firstLegal(context, new BridgeBidContract(2, 4));
    }

    /** Ребид открывающего 2♦ после вопроса 2NT (10+): описание точной формы. */
    private BridgeBid rebidAfterTwoDiamondsAsking(BotContext context, HandEvaluation hand, int hcp) {
        int c = hand.length(0);
        int d = hand.length(1);
        int h = hand.length(2);
        int s = hand.length(3);
        if (c == 5 && d == 1 && s == 4) return firstLegal(context, new BridgeBidContract(3, 0));
        if (c == 5 && d == 1 && s == 3) return firstLegal(context, new BridgeBidContract(3, 1));
        if (c == 5 && d == 0) {
            return firstLegal(context, new BridgeBidContract(hcp >= 13 ? 4 : 3, 0));
        }
        if (hcp >= 13) {
            if (d == 1 && hand.highHonors(1) >= 1) return firstLegal(context, new BridgeBidContract(3, 4));
            return firstLegal(context, new BridgeBidContract(3, 3));
        }
        return firstLegal(context, new BridgeBidContract(3, 2));
    }

    // ------------------------------------------------------------------
    // Дальнейшая торговля и защита
    // ------------------------------------------------------------------

    private BridgeBid continueOwnAuction(BotContext context, HandEvaluation hand,
            BridgeBidContract lastContract) {
        int hcp = hand.hcp();
        int trump = lastContract.getSuit();
        int level = lastContract.getLevel();
        int tricks = expectedTricks(context, hand, trump == 4 ? 4 : trump);
        int safeLevel = maxSafeLevel(context, hand, trump == 4 ? 4 : trump);

        if (trump <= 3 && hand.length(trump) >= 3 && level < 4 && tricks >= level + 6) {
            int target = Math.min(4, Math.max(level + 1, tricks - 6));
            BridgeBidContract raise = firstLegalContract(context, new BridgeBidContract(target, trump));
            if (raise != null) return raise;
        }
        if (hand.hasAllStoppers() && hcp >= 15 && level < 3) {
            int ntLevel = Math.min(3, Math.max(level + 1, tricks - 6));
            BridgeBidContract nt = firstLegalContract(context, new BridgeBidContract(ntLevel, 4));
            if (nt != null && nt.getLevel() <= safeLevel + 1) return nt;
        }
        if (tricks >= 13 && level < 7 && hcp >= 20) return firstLegal(context, new BridgeBidContract(7, trump));
        if (tricks >= 12 && level < 6 && hcp >= 16) return firstLegal(context, new BridgeBidContract(6, trump));
        if (tricks >= 9 && level < 3 && (trump == 4 || trump >= 2 || hcp >= 18)) {
            return firstLegal(context, new BridgeBidContract(3, trump == 4 ? 4 : trump));
        }
        if (tricks >= 10 && level < 4 && trump >= 2) {
            return firstLegal(context, new BridgeBidContract(4, trump));
        }
        if (tricks >= 11 && level < 5 && trump <= 1) {
            return firstLegal(context, new BridgeBidContract(5, trump));
        }
        return new BridgePass();
    }

    private BridgeBid competitiveBid(BotContext context, HandEvaluation hand,
            BridgeBidContract lastContract, boolean weBid) {
        int hcp = hand.hcp();
        int level = lastContract.getLevel();
        int suit = lastContract.getSuit();
        int longest = hand.longestSuit();
        int longestLen = hand.length(longest);

        if (weBid) {
            int tricks = expectedTricks(context, hand, suit == 4 ? 4 : suit);
            if (tricks >= 10 && suit >= 2 && level < 4) {
                return firstLegal(context, new BridgeBidContract(4, suit));
            }
            if (tricks >= 9 && suit == 4 && level < 3) {
                return firstLegal(context, new BridgeBidContract(3, 4));
            }
            if (hand.length(suit) >= 3 && tricks >= level + 6 && level < 4) {
                return firstLegal(context, new BridgeBidContract(Math.min(4, level + 1), suit));
            }
            return new BridgePass();
        }

        // Вмешательство: 1-й уровень с 8+ HCP и 5+ мастью, 2-й уровень с 11+ HCP
        int minHcp = level <= 1 ? 8 : 11;
        if (hcp >= minHcp && longestLen >= 5 && longest != suit) {
            int target = level + 1;
            if (target <= 3 && (hcp >= minHcp + 3 || longestLen >= 6)) {
                return firstLegal(context, new BridgeBidContract(target, longest));
            }
        }
        if (level <= 1 && hcp >= 12 && hand.hasAllStoppers()) {
            return firstLegal(context, new BridgeBidContract(1, 4));
        }
        return new BridgePass();
    }

    // ------------------------------------------------------------------
    // Вспомогательные методы
    // ------------------------------------------------------------------

    /** Сделал ли указанный игрок хотя бы одну заявку-контракт. */
    private static boolean hasContractBid(BotContext context, int seat) {
        List<BridgeBid> bids = context.auction().getBids();
        for (int i = 0; i < bids.size(); i++) {
            if (bids.get(i).isContract() && (context.auction().getFirst() + i) % 4 == seat) return true;
        }
        return false;
    }

    /** Сбалансированная рука: не более одной 4+ масти и все масти 2+. */
    private static boolean isBalanced(HandEvaluation hand) {
        return hand.suitsOfAtLeast(4) <= 1 && hand.length(0) >= 2 && hand.length(1) >= 2
                && hand.length(2) >= 2 && hand.length(3) >= 2;
    }

    private static boolean fiveCardMajor(HandEvaluation hand) {
        return hand.length(2) >= 5 || hand.length(3) >= 5;
    }

    /** Трёхцветная рука с короткими бубнами (4414, 4315, 3415, 4405). */
    private static boolean isThreeSuitedShortDiamonds(HandEvaluation hand) {
        int c = hand.length(0);
        int d = hand.length(1);
        int h = hand.length(2);
        int s = hand.length(3);
        return d <= 1 && c >= 4 && c <= 5 && s >= 3 && s <= 4 && h >= 3 && h <= 4
                && s + h + c + d == 13;
    }

    /** Рука ровно 4441: три 4-карточные масти и один синглтон. */
    private static boolean is4441(HandEvaluation hand) {
        return hand.suitsOfAtLeast(4) == 3 && hand.hasSingleton() && !hand.hasVoid();
    }

    /** Масть синглтона или ренона (для сплинтеров и ответов 4441), или -1. */
    private static int singletonSuit(HandEvaluation hand) {
        for (int suit = 0; suit < 4; suit++) {
            if (hand.length(suit) == 1) return suit;
        }
        for (int suit = 0; suit < 4; suit++) {
            if (hand.length(suit) == 0) return suit;
        }
        return -1;
    }

    private static BridgeBidContract firstContract(BotContext context, int pairParity) {
        List<BridgeBidContract> contracts = pairContracts(context, pairParity);
        return contracts.isEmpty() ? null : contracts.get(0);
    }

    private static BridgeBidContract partnerLastContract(BotContext context, int partner) {
        List<BridgeBidContract> contracts = new ArrayList<>();
        List<BridgeBid> bids = context.auction().getBids();
        for (int i = 0; i < bids.size(); i++) {
            if (bids.get(i) instanceof BridgeBidContract c
                    && (context.auction().getFirst() + i) % 4 == partner) {
                contracts.add(c);
            }
        }
        return contracts.isEmpty() ? new BridgeBidContract(0, 4) : contracts.get(contracts.size() - 1);
    }

    private static int partnerSuit(BotContext context, int partner) {
        BridgeBidContract contract = partnerLastContract(context, partner);
        return contract.getLevel() == 0 ? -1 : contract.getSuit();
    }

    private static BridgeBid firstLegal(BotContext context, BridgeBidContract... candidates) {
        BridgeBidContract contract = firstLegalContract(context, candidates);
        return contract != null ? contract : new BridgePass();
    }

    private static BridgeBidContract firstLegalContract(BotContext context, BridgeBidContract... candidates) {
        for (BridgeBidContract candidate : candidates) {
            if (context.auction().canBid(candidate)) return candidate;
        }
        return null;
    }
}
