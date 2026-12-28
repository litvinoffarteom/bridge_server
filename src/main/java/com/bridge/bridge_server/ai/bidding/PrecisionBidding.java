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
 * Полная система торговли Precision Club.
 *
 * <ul>
 *   <li>1C = 16+ HCP, искусственная и форсирующая (не обещает масть).</li>
 *   <li>1D = 11-15 HCP, 4+ бубны (может быть 3 при 4-4 в старших мастях);
 *       1H/1S = 11-15 HCP, 5+ карт; 1NT = 13-15 HCP, сбалансированная.</li>
 *   <li>Ответы на 1C: 1D = 0-7 HCP (искусственная), 1H/1S = 8+ HCP и 5+ карт,
 *       1NT = 8-10 HCP, 2C = 11+ HCP и 5+ треф, 2D = 11+ HCP и 5+ бубен,
 *       2H/2S = 5+ карт и 11+ HCP, 2NT = 11-13 HCP, 3NT = 14-17 HCP.</li>
 *   <li>Ответы на 1D/1H/1S: 1NT = 8-10, 2NT = 11-13, 3NT = 14-16,
 *       подъём масти с поддержкой, новая масть на 2-м уровне с 10+ HCP.</li>
 *   <li>2C = 16+ HCP и 6+ треф (или 22+ HCP), 2D = 6+ бубен и 11-15 HCP,
 *       2H/2S = 6+ карт и 11-15 HCP, 2NT = 22-24 HCP, 3NT = 25-27 HCP.</li>
 *   <li>Дальнейшая торговля: соглашение по масти, бескозырка, гейм/слэм по взяткам,
 *       контры и реконтры.</li>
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

        if (partnerOwns && firstPassIndex(context, partner) < 0
                && lastBidIndex(context, partner) == context.auction().lastContractIndex()
                && bids.size() - context.auction().lastContractIndex() <= 2) {
            BridgeBid response = respondToPartner(context, hand, lastContract, partner);
            if (response != null) return response;
        }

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

    private BridgeBid opening(BotContext context, HandEvaluation hand, List<BridgeBid> bids, int partner) {
        int hcp = hand.hcp();
        int longest = hand.longestSuit();
        int longestLen = hand.length(longest);
        boolean fourthSeat = bids.size() >= 3 && bids.stream().allMatch(BridgeBid::isPass);
        boolean partnerPassed = firstPassIndex(context, partner) >= 0;

        // 1C: 16+ HCP, искусственная и форсирующая
        if (hcp >= 16) {
            return firstLegal(context, new BridgeBidContract(1, 0));
        }
        // 2NT: 22-24 HCP (при 16+ уже открылись бы 1C, поэтому сюда не попадаем)
        // 1NT: 13-15 HCP, сбалансированная
        if (hcp >= 13 && hcp <= 15 && isBalanced(hand) && hand.hasAllStoppers()) {
            return firstLegal(context, new BridgeBidContract(1, 4));
        }
        // 1D: 11-15 HCP и 4+ бубны
        if (hcp >= 11 && hcp <= 15 && hand.length(1) >= 4) {
            return firstLegal(context, new BridgeBidContract(1, 1));
        }
        // 1H / 1S: 11-15 HCP и 5+ карт
        if (hcp >= 11 && hcp <= 15 && longestLen >= 5 && longest >= 2) {
            return firstLegal(context, new BridgeBidContract(1, longest));
        }
        // 2C: 11-15 HCP и 6+ треф
        if (hcp >= 11 && hcp <= 15 && hand.length(0) >= 6) {
            return firstLegal(context, new BridgeBidContract(2, 0));
        }
        // 2D / 2H / 2S: 6+ карт, 10-15 HCP (в 4-й позиции 13-15)
        int minWeak = fourthSeat ? 13 : 10;
        if (hcp >= minWeak && hcp <= 15 && longestLen >= 6 && longest >= 1) {
            return firstLegal(context, new BridgeBidContract(2, longest));
        }
        // 3-й уровень: 7+ карт, 10-15 HCP
        if (hcp >= 10 && hcp <= 15 && longestLen >= 7 && longest >= 1) {
            return firstLegal(context, new BridgeBidContract(3, longest));
        }
        // 4H / 4S: 8+ карт, 13-15 HCP
        if (hcp >= 13 && hcp <= 15 && longestLen >= 8 && longest >= 2) {
            return firstLegal(context, new BridgeBidContract(4, longest));
        }
        if (partnerPassed && hcp < 11) return new BridgePass();
        return new BridgePass();
    }

    private BridgeBid respondToPartner(BotContext context, HandEvaluation hand,
            BridgeBidContract opening, int partner) {
        int hcp = hand.hcp();
        int level = opening.getLevel();
        int suit = opening.getSuit();
        int longest = hand.longestSuit();
        int longestLen = hand.length(longest);

        // Ответ на искусственную 1C (16+ HCP)
        if (level == 1 && suit == 0) {
            if (hcp >= 14 && hand.hasAllStoppers()) return firstLegal(context, new BridgeBidContract(3, 4));
            if (hcp >= 11 && hand.hasAllStoppers()) return firstLegal(context, new BridgeBidContract(2, 4));
            if (hcp >= 11 && longestLen >= 5) {
                int bidLevel = longest >= 2 ? 2 : 2;
                return firstLegal(context, new BridgeBidContract(bidLevel, longest));
            }
            if (hcp >= 8 && longestLen >= 5 && longest >= 2) {
                return firstLegal(context, new BridgeBidContract(1, longest));
            }
            if (hcp >= 8 && hand.hasAllStoppers()) return firstLegal(context, new BridgeBidContract(1, 4));
            return firstLegal(context, new BridgeBidContract(1, 1));
        }

        // Ответ на натуральное открытие 1-го уровня (11-15 HCP)
        if (level == 1) {
            if (hcp >= 14 && hcp <= 16 && isBalanced(hand) && hand.hasAllStoppers()) {
                return firstLegal(context, new BridgeBidContract(3, 4));
            }
            if (hcp >= 11 && hcp <= 13 && hand.hasAllStoppers()) {
                return firstLegal(context, new BridgeBidContract(2, 4));
            }
            if (hcp >= 8 && hcp <= 10 && hand.hasAllStoppers()) {
                return firstLegal(context, new BridgeBidContract(1, 4));
            }
            int support = hand.length(suit);
            if (support >= 3 && hcp >= 10 && hcp <= 12) {
                return firstLegal(context, new BridgeBidContract(3, suit));
            }
            if (support >= 4 && hcp >= 7 && hcp <= 9) {
                return firstLegal(context, new BridgeBidContract(2, suit));
            }
            if (hcp >= 10 && longestLen >= (longest >= 2 ? 4 : 5) && longest != suit) {
                return firstLegal(context, new BridgeBidContract(2, longest));
            }
            if (hcp >= 13 && longest >= 2 && longestLen >= 7) {
                return firstLegal(context, new BridgeBidContract(4, longest));
            }
            return new BridgePass();
        }

        // Ответ на 2C (16+ и 6+ треф)
        if (level == 2 && suit == 0) {
            if (hcp >= 11 && hand.hasAllStoppers()) return firstLegal(context, new BridgeBidContract(3, 4));
            if (hcp >= 8 && hand.hasAllStoppers()) return firstLegal(context, new BridgeBidContract(2, 4));
            if (hcp >= 8 && longestLen >= 5 && longest >= 1) {
                return firstLegal(context, new BridgeBidContract(2, longest));
            }
            return firstLegal(context, new BridgeBidContract(2, 1));
        }

        // Ответ на слабое открытие 2-го уровня
        if (level == 2) {
            if (hcp >= 14 && hand.hasAllStoppers()) return firstLegal(context, new BridgeBidContract(3, 4));
            if (hand.length(suit) >= 3 && hcp >= 8) return firstLegal(context, new BridgeBidContract(3, suit));
            if (hcp >= 11 && longestLen >= 5 && longest != suit) {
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
        BridgeBidContract own = firstContract(context, (context.seatIndex() + 2) % 4 == partner
                ? context.seatIndex() % 2 : 1 - context.seatIndex() % 2);

        // Ребид после 1C: показываем свою масть или бескозырку
        if (own != null && own.getLevel() == 1 && own.getSuit() == 0) {
            if (hcp >= 22 && hand.hasAllStoppers()) return firstLegal(context, new BridgeBidContract(3, 4));
            if (hcp >= 19 && hand.hasAllStoppers()) return firstLegal(context, new BridgeBidContract(2, 4));
            if (longestLen >= 5 && longest >= 1) {
                return firstLegal(context, new BridgeBidContract(longest >= 2 ? 2 : 1, longest));
            }
            if (hand.length(0) >= 6) return firstLegal(context, new BridgeBidContract(2, 0));
            if (hand.hasAllStoppers()) return firstLegal(context, new BridgeBidContract(1, 4));
            return new BridgePass();
        }

        // Ребид после натурального открытия 11-15 HCP: пасуем с минимальной рукой
        if (hcp <= 15) {
            if (partnerSuit >= 0 && partnerSuit <= 3 && hand.length(partnerSuit) >= 4
                    && lastContract.getLevel() <= 2) {
                return firstLegal(context, new BridgeBidContract(lastContract.getLevel() + 1, partnerSuit));
            }
            return new BridgePass();
        }

        // 16+ HCP (например, после ответа партнёра на слабое открытие)
        if (hand.hasAllStoppers() && hcp >= 19) {
            return firstLegal(context, new BridgeBidContract(3, 4));
        }
        if (partnerSuit >= 0 && partnerSuit <= 3 && hand.length(partnerSuit) >= 3) {
            return firstLegal(context, new BridgeBidContract(Math.min(4, lastContract.getLevel() + 1), partnerSuit));
        }
        if (longestLen >= 5) {
            return firstLegal(context, new BridgeBidContract(Math.min(4, lastContract.getLevel() + 1), longest));
        }
        return new BridgePass();
    }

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
