package com.bridge.bridge_server.ai.bidding;

import java.util.List;

import com.bridge.bridge_server.ai.bot.BotContext;
import com.bridge.bridge_server.ai.hand.HandEvaluation;
import com.bridge.bridge_server.common.bid.BridgeBid;
import com.bridge.bridge_server.common.bid.BridgeBidContract;
import com.bridge.bridge_server.common.bid.BridgeDouble;
import com.bridge.bridge_server.common.bid.BridgePass;
import com.bridge.bridge_server.common.bid.BridgeRedouble;

/**
 * Полная система торговли SAYC (Standard American Yellow Card).
 *
 * <ul>
 *   <li>Открытие 1-го уровня: 11+ HCP, натуральная масть длиной 5+ (1D может быть 4+);
 *       1NT = 15-17 HCP и сбалансированная рука.</li>
 *   <li>Открытие 2-го уровня: 2C = 22+ HCP (форсирующий), 2D/2H/2S = 6+ карт и 5-10 HCP
 *       (слабый двухуровневый блок), 2NT = 20-21 HCP, 3-го уровня — блок(0-10)</li>
 *   <li>Ответы: новая масть на 1-м уровне = 6+ HCP и 4+ карт; 1NT = 6-10 после минора
 *       и 6-12 после мажора; 2/3-й уровень в масти = 10+ (5+ карт),
 *       джамп в новую масть = солидная масть и 16+ HCP, 3NT = 16-18 HCP,
 *       4H/4S = 13+ HCP и 7+ карт, 4C/4D = 5-6 карт и 13+ HCP.</li>
 *   <li>Ребид открывающего: 1NT = 12-14, 2NT = 18-19, подъём масти партнёра,
 *       новая масть = 5+ карт и 16+ HCP.</li>
 *   <li>Дальнейшая торговля: соглашение по масти, бескозырка с остановками,
 *       гейм/слэм по оценке взяток, контра на высокие контракты и реконтра.</li>
 * </ul>
 */
public final class SaycBidding extends BiddingEngine {

    @Override
    public BiddingSystem system() {
        return BiddingSystem.SAYC;
    }

    @Override
    public BridgeBid chooseBid(BotContext context) {
        HandEvaluation hand = HandEvaluation.of(context.hand());
        List<BridgeBid> bids = context.auction().getBids();
        int seat = context.seatIndex();
        int bidder = context.bidderIndex();
        int partner = (seat + 2) % 4;
        int myParity = seat % 2;
        int owner = contractOwnerIndex(context);
        boolean partnerOwns = owner >= 0 && owner % 2 == myParity;
        boolean weBid = firstContractIndex(context, myParity) >= 0;
        boolean theyBid = firstContractIndex(context, 1 - myParity) >= 0;
        BridgeBidContract lastContract = context.auction().lastContract();
        BridgeBid lastCall = context.auction().lastCall();

        // 1. Контра / реконтра
        BridgeBid doubleOrRedouble = considerDouble(context, hand, lastContract, lastCall, owner, myParity);
        if (doubleOrRedouble != null) return doubleOrRedouble;

        // 2. Открытие (никто ещё не называл контракт)
        if (lastContract == null) {
            return opening(context, hand, bids, seat, bidder, partner);
        }

        // 3. Первый ответ на открытие партнёра
        if (partnerOwns && lastBidIndex(context, seat) < firstContractIndex(context, myParity)
                && lastBidIndex(context, partner) == context.auction().lastContractIndex()
                && bids.size() - context.auction().lastContractIndex() <= 2) {
            BridgeBid response = respondToPartner(context, hand, lastContract, partner);
            if (response != null) return response;
        }

        // 4. Ребид открывающего после ответа партнёра
        if (partnerOwns
                && lastBidIndex(context, seat) == firstContractIndex(context, myParity)
                && lastBidIndex(context, partner) > lastBidIndex(context, seat)) {
            BridgeBid rebid = openerRebid(context, hand, lastContract, partner);
            if (rebid != null) return rebid;
        }

        // 5. Дальнейшая торговля своей пары
        if (partnerOwns) {
            BridgeBid raise = continueOwnAuction(context, hand, lastContract, partner);
            if (raise != null) return raise;
        }

        // 6. Вмешательство / защита
        if (theyBid) {
            BridgeBid competitive = competitiveBid(context, hand, lastContract, owner, weBid);
            if (competitive != null) return competitive;
        }

        return new BridgePass();
    }

    private BridgeBid considerDouble(BotContext context, HandEvaluation hand,
            BridgeBidContract lastContract, BridgeBid lastCall, int owner, int myParity) {
        if (lastCall instanceof BridgeDouble && owner >= 0 && owner % 2 == myParity
                && context.auction().canBid(new BridgeRedouble())) {
            // Реконтра только при явном преимуществе: контракт должен быть надёжно выполнен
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
            // Контра, когда контракт противника, скорее всего, не будет выполнен
            if (opponentTricks <= level + 4 && hand.hcp() >= 8
                    && (level >= 3 || hand.hcp() >= 14)) return new BridgeDouble();
        }
        return null;
    }

    private BridgeBid opening(BotContext context, HandEvaluation hand, List<BridgeBid> bids,
            int seat, int bidder, int partner) {
        int hcp = hand.hcp();
        int cLength = hand.length(0);
        int dLength = hand.length(1);
        int hLength = hand.length(2);
        int sLength = hand.length(3);
        boolean balanced = isBalanced(hand);
        // 3NT: 25-27 HCP, сбалансированная рука
        if (hcp >= 25 && hcp <= 27 && balanced)
            return new BridgeBidContract(3, 4);

        // 1NT: 15-17 HCP, сбалансированная рука
        if (hcp >= 15 && hcp <= 17 && balanced)
            return new BridgeBidContract(1, 4);

        // 2NT: 20-21 HCP, сбалансированная рука
        if (hcp >= 20 && hcp <= 21 && balanced)
            return new BridgeBidContract(2, 4);

        // 2C: 22+ HCP, форсирует гейм
        if (hcp >= 22)
            return new BridgeBidContract(2, 0);

        // 1-й уровень
        if(hcp >= 11){
            if(sLength >= 5) return new BridgeBidContract(1, 3);
            if(hLength >= 5) return new BridgeBidContract(1, 2);
            if(cLength==3 && dLength == 3) return new BridgeBidContract(1, 0);
            if(cLength==4 && dLength == 4) return new BridgeBidContract(1, 1);
            if(cLength >= 3 && cLength > dLength) return new BridgeBidContract(1, 0);
            return new BridgeBidContract(1, 1);
        }
        
        // Слабый блок на 2-м уровне: 6+ карт в масти, 5-10 HCP
        if(hcp>=5 && hcp <= 10){
            if(dLength>=6) return new BridgeBidContract(2, 1);
            if(hLength>=6) return new BridgeBidContract(2, 2);
            if(sLength>=6) return new BridgeBidContract(2, 3);
        }

        // Слабый блок на 3-м уровне: длинная масть, 0-10 HCP
        if(hcp <= 10){
            if(cLength>=7) return new BridgeBidContract(3, 0);
            if(dLength>=7) return new BridgeBidContract(3, 1);
            if(hLength>=7) return new BridgeBidContract(3, 2);
            if(sLength>=7) return new BridgeBidContract(3, 3);
        }
        return new BridgePass();
    }

    private BridgeBid respondToPartner(BotContext context, HandEvaluation hand,
            BridgeBidContract opening, int partner) {
        int hcp = hand.hcp();
        int level = opening.getLevel();
        int suit = opening.getSuit();
        int longest = hand.longestSuit();
        int longestLen = hand.length(longest);

        if (level == 2 && suit == 0) {
            // Ответ на 2C (22+): 2D = 0-7 HCP, 2H/2S = 8+ (5+ карт), 2NT = 8-10, 3NT = 11+
            if (hcp >= 11 && hand.hasAllStoppers()) return firstLegal(context, new BridgeBidContract(3, 4));
            if (hcp >= 8 && hand.hasAllStoppers()) return firstLegal(context, new BridgeBidContract(2, 4));
            if (hcp >= 8 && longestLen >= 5 && longest >= 2) {
                return firstLegal(context, new BridgeBidContract(2, longest));
            }
            return firstLegal(context, new BridgeBidContract(2, 1));
        }

        if (level == 1) {
            // На 1-м уровне: 6+ HCP и 4+ карт; новая масть форсирует на круг.
            if (hcp >= 6) {
                for (int newSuit = 2; newSuit <= 3; newSuit++) {
                    if (newSuit > suit && hand.length(newSuit) >= 4
                            && context.auction().canBid(new BridgeBidContract(1, newSuit))) {
                        return new BridgeBidContract(1, newSuit);
                    }
                }
            }
            // 1NT: 6-10 после минорного открытия, 6-12 после мажорного.
            int ntMax = suit <= 1 ? 10 : 12;
            if (hcp >= 6 && hcp <= ntMax
                    && longestLen < 6 && hand.suitsOfAtLeast(4) <= 2) {
                return firstLegal(context, new BridgeBidContract(1, 4));
            }
            // Джамп в новую масть: 16+ HCP, солидная 6+ масть
            if (hcp >= 16 && longestLen >= 6 && longest != suit && longest >= 2
                    && hand.suitHcp(longest) >= 7) {
                return firstLegal(context, new BridgeBidContract(3, longest));
            }
            // 3NT: 16-18 HCP, сбалансированная, все остановки
            if (hcp >= 16 && hcp <= 18 && isBalanced(hand) && hand.hasAllStoppers()) {
                return firstLegal(context, new BridgeBidContract(3, 4));
            }
            // Подъём масти открытия: 3 карты поддержки и 10-12 HCP (или 4 карты и 7-9)
            int support = hand.length(suit);
            if (support >= 3 && hcp >= 10 && hcp <= 12) {
                return firstLegal(context, new BridgeBidContract(3, suit));
            }
            if (support >= 4 && hcp >= 7 && hcp <= 9) {
                return firstLegal(context, new BridgeBidContract(2, suit));
            }
            // Новая масть на 2-м уровне: 10+ HCP, 5+ карт (4+ для старшей масти)
            if (hcp >= 10 && longestLen >= (longest >= 2 ? 4 : 5) && longest != suit) {
                return firstLegal(context, new BridgeBidContract(2, longest));
            }
            // 4H/4S: 13+ HCP и 7+ карт в старшей масти
            if (hcp >= 13 && longest >= 2 && longestLen >= 7) {
                return firstLegal(context, new BridgeBidContract(4, longest));
            }
            // 4C/4D: 13+ HCP и 5-6 карт
            if (hcp >= 13 && longest <= 1 && longestLen >= 5) {
                return firstLegal(context, new BridgeBidContract(4, longest));
            }
            // Слабый ответ 1NT при отсутствии лучшего варианта
            if (hcp >= 6 && hcp <= ntMax && hand.hasAllStoppers()) {
                return firstLegal(context, new BridgeBidContract(1, 4));
            }
            return new BridgePass();
        }

        // Ответ на открытие 2-го уровня (не 2C)
        if (level == 2) {
            if (hcp >= 11 && hand.hasAllStoppers()) return firstLegal(context, new BridgeBidContract(3, 4));
            if (hand.length(suit) >= 3 && hcp >= 7) return firstLegal(context, new BridgeBidContract(3, suit));
            if (hcp >= 10 && longestLen >= 5 && longest != suit) {
                return firstLegal(context, new BridgeBidContract(3, longest));
            }
            return new BridgePass();
        }

        return new BridgePass();
    }

    private BridgeBid openerRebid(BotContext context, HandEvaluation hand,
            BridgeBidContract lastContract, int partner) {
        int hcp = hand.hcp();
        int longest = hand.longestSuit();
        int longestLen = hand.length(longest);
        int partnerSuit = partnerSuit(context, partner);
        int partnerLevel = partnerLastContract(context, partner).level();

        // 2NT: 18-19 HCP, все остановки
        if (hcp >= 18 && hcp <= 19 && hand.hasAllStoppers()) {
            return firstLegal(context, new BridgeBidContract(2, 4));
        }
        // 3NT: 22-24 HCP, все остановки
        if (hcp >= 22 && hcp <= 24 && hand.hasAllStoppers()) {
            return firstLegal(context, new BridgeBidContract(3, 4));
        }
        // Подъём масти партнёра с 4+ картами
        if (partnerSuit >= 0 && partnerSuit <= 3 && hand.length(partnerSuit) >= 4
                && hcp >= 13 && hcp <= 16) {
            return firstLegal(context, new BridgeBidContract(partnerLevel + 1, partnerSuit));
        }
        // Повтор своей масти: 6+ карт
        BridgeBidContract own = firstContract(context, (context.seatIndex() + 2) % 4 == partner
                ? context.seatIndex() % 2 : 1 - context.seatIndex() % 2);
        if (own != null && own.getSuit() <= 3 && longestLen >= 6 && longest == own.getSuit()) {
            int target = hcp >= 17 ? own.getLevel() + 2 : own.getLevel() + 1;
            return firstLegal(context, new BridgeBidContract(target, own.getSuit()));
        }
        // 1NT: 12-14 HCP, сбалансированная
        if (hcp >= 12 && hcp <= 14 && isBalanced(hand) && hand.hasAllStoppers()) {
            return firstLegal(context, new BridgeBidContract(1, 4));
        }
        // Новая масть: 5+ карт и 16+ HCP
        if (hcp >= 16 && longestLen >= 5 && (partnerSuit < 0 || longest != partnerSuit)) {
            return firstLegal(context, new BridgeBidContract(2, longest));
        }
        return new BridgePass();
    }

    private BridgeBid continueOwnAuction(BotContext context, HandEvaluation hand,
            BridgeBidContract lastContract, int partner) {
        int hcp = hand.hcp();
        int trump = lastContract.getSuit();
        int level = lastContract.getLevel();
        int tricks = expectedTricks(context, hand, trump == 4 ? 4 : trump);
        int safeLevel = maxSafeLevel(context, hand, trump == 4 ? 4 : trump);

        // Согласуем масть, если у нас 3+ карты и контракт ещё не на гейме
        if (trump <= 3 && hand.length(trump) >= 3 && level < 4 && tricks >= level + 6) {
            int target = Math.min(4, Math.max(level + 1, tricks - 6));
            BridgeBidContract raise = firstLegalContract(context, new BridgeBidContract(target, trump));
            if (raise != null) return raise;
        }
        // Бескозырка с остановками и достаточными очками
        if (hand.hasAllStoppers() && hcp >= 15 && level < 3) {
            int ntLevel = Math.min(3, Math.max(level + 1, tricks - 6));
            BridgeBidContract nt = firstLegalContract(context, new BridgeBidContract(ntLevel, 4));
            if (nt != null && nt.getLevel() <= safeLevel + 1) return nt;
        }
        // Гейм и слэм по числу взяток (с запасом, чтобы не заказывать безнадёжный слэм)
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
            BridgeBidContract lastContract, int owner, boolean weBid) {
        int hcp = hand.hcp();
        int level = lastContract.getLevel();
        int suit = lastContract.getSuit();
        int longest = hand.longestSuit();
        int longestLen = hand.length(longest);

        // Защита своей масти: подъём до гейма, если хватает взяток
        if (weBid) {
            int trump = suit;
            int tricks = expectedTricks(context, hand, trump == 4 ? 4 : trump);
            if (tricks >= 10 && trump >= 2 && level < 4) {
                return firstLegal(context, new BridgeBidContract(4, trump));
            }
            if (tricks >= 9 && trump == 4 && level < 3) {
                return firstLegal(context, new BridgeBidContract(3, 4));
            }
            if (hand.length(trump) >= 3 && tricks >= level + 6 && level < 4) {
                return firstLegal(context, new BridgeBidContract(Math.min(4, level + 1), trump));
            }
            return new BridgePass();
        }

        // Вмешательство: 1-й уровень с 8+ HCP и 5+ мастью, 2-й уровень с 11+ HCP
        int minHcp = level <= 1 ? 8 : 10;
        if (hcp >= minHcp && longestLen >= 5 && longest != suit) {
            int target = level + 1;
            if (target <= 3 && (hcp >= minHcp + 3 || longestLen >= 6)) {
                return firstLegal(context, new BridgeBidContract(target, longest));
            }
        }
        if (level <= 1 && hcp >= 15 && hcp <= 18 && hand.hasAllStoppers()) {
            return firstLegal(context, new BridgeBidContract(1, 4));
        }
        return new BridgePass();
    }

    private static boolean isBalanced(HandEvaluation hand) {
        return hand.suitsOfAtLeast(4) <= 1 && hand.length(0) >= 2 && hand.length(1) >= 2
                && hand.length(2) >= 2 && hand.length(3) >= 2;
    }

    private static BridgeBidContract firstContract(BotContext context, int pairParity) {
        List<BridgeBidContract> contracts = pairContracts(context, pairParity);
        return contracts.isEmpty() ? null : contracts.get(0);
    }

    private static BridgeBidContract partnerLastContract(BotContext context, int partner) {
        List<BridgeBidContract> contracts = new java.util.ArrayList<>();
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
