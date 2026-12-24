package com.bridge.bridge_server.common;

import java.util.ArrayList;

import com.bridge.bridge_server.common.bid.BridgeBid;
import com.bridge.bridge_server.common.bid.BridgeBidContract;
import com.bridge.bridge_server.common.bid.BridgeDouble;
import com.bridge.bridge_server.common.bid.BridgePass;
import com.bridge.bridge_server.common.bid.BridgeRedouble;
import com.bridge.bridge_server.exception.BiddingEndException;
import com.bridge.bridge_server.exception.BiddingException;

public class Auction {
    /**
     * 0 - никто
     * 1 - NORTH SOUTH
     * 2 - EAST WEST
     * 3 - все
     */
    private final int vul;
    /**
     * 0 - NORTH
     * 1 - EAST
     * 2 - SOUTH
     * 3 - WEST
     */
    private final int first;
    private final ArrayList<BridgeBid> bids = new ArrayList<>();
    private Auction(int first, int vul){
        this.first = first;
        this.vul = vul;
    }

    public static Auction Auction_of(int first, int vul){
        if(first < 0 || first > 3) throw new IllegalArgumentException("first must be in [0, 3]");
        if(vul < 0 || vul > 3) throw new IllegalArgumentException("vul must be in [0, 3]");
        return new Auction(first, vul);
    }

    /**
     * Проверка, закончился ли уже аукцион
     * @return true - да, false - нет
     */
    public boolean isEnd(){
        int size = this.bids.size();
        if (size < 4) return false;
        return this.bids.get(size - 1).isPass() &&
               this.bids.get(size - 2).isPass() &&
               this.bids.get(size - 3).isPass();
    }
    /**
     * Определяет последнюю значащую заявку
     * @return последняя значащая заявка или null, если нет
     */
    public BridgeBid lastCall(){
        for(int i = bids.size() - 1; i >= 0; i--){
            BridgeBid bid = this.bids.get(i);
            if(!bid.isPass()) return bid;
        }
        return null;
    }

    /**
     * Определяет последний заявленный контракт, без учета контры
     * @return контракт или null, если нет
     */
    public BridgeBidContract lastContract(){
        for(int i = bids.size() - 1; i >= 0; i--){
            BridgeBid bid = this.bids.get(i);
            if(bid instanceof BridgeBidContract contract) return contract;
        }
        return null;
    }

    /**
     * Определяет последнюю значащую заявку и возвращает её индекс
     * @return индекс значащей заявки или -1, если её нет
     */
    public int lastCallIndex(){
        for(int i = bids.size() - 1; i >= 0; i--){
            BridgeBid bid = this.bids.get(i);
            if(!bid.isPass()) return i;
        }
        return -1;
    }

    /**
     * Определяет индекс последнего заявленного контракта, без учета контры
     * @return индекс контракта или -1, если нет
     */
    public int lastContractIndex(){
        for(int i = bids.size() - 1; i >= 0; i--){
            BridgeBid bid = this.bids.get(i);
            if(bid.isContract()) return i;
        }
        return -1;
    }
    /**
     * Проверка валидности заявки без учета возможного окончания аукциона
     * @param bid проверяемая заявка
     * @return да/нет
     */
    private boolean checkBid(BridgeBid bid){
        return switch(bid){
            case BridgePass _ -> true;
            case BridgeDouble _ -> this.lastCall() instanceof BridgeBidContract
                    && this.isOpponentTurn();
            case BridgeRedouble _ -> this.lastCall() instanceof BridgeDouble
                    && this.isOpponentTurn();
            case BridgeBidContract contract -> {
                BridgeBidContract lastContract = this.lastContract();
                yield contract.isValid()
                        && (lastContract == null || contract.compareTo(lastContract) > 0);
            }
        };
    }

    /**
     * Контра и реконтра допустимы только от противника того,
     * кто сделал последнюю значащую заявку
     */
    private boolean isOpponentTurn(){
        return (this.bids.size() - this.lastCallIndex() - 1)%2 == 0;
    }


    /**
     * Индекс игрока, который впервые назвал масть последнего контракта (декларант)
     * @param contract последний контракт
     * @return индекс декларанта или -1, если заявка не найдена
     */
    private int declarerIndex(BridgeBidContract contract){
        int winnerPairParity = ((this.lastContractIndex() + this.first)%4)%2;
        for(int i = 0; i < this.bids.size(); i++){
            BridgeBid bid = this.bids.get(i);
            if(bid instanceof BridgeBidContract c && c.getSuit() == contract.getSuit()){
                int player = (i + this.first)%4;
                // масть могла первым назвать и противник — декларант только из пары победителя
                if(player%2 == winnerPairParity) return player;
            }
        }
        return -1;
    }

    /**
     * Определяет победившую пару и её итоговый контракт
     * @return индекс декларанта и контракт или null, если торговля не закончена
     *         либо все заявки — пасы
     */
    public Pair<Integer, Contract> getDeclarerIndexAndContract(){
        if(!this.isEnd()) return null;
        BridgeBidContract contract = this.lastContract();
        if(contract == null) return null;
        BridgeBid call = this.lastCall();

        int contractWinnerIndex = this.declarerIndex(contract);
        if(contractWinnerIndex < 0) return null;

        int d = 0;

        if(call != null && call.isDouble()) d = 1;
        if(call != null && call.isRedouble()) d = 2;

        boolean v = false;
        if(this.vul == 3) v = true;
        if(this.vul == 1 && contractWinnerIndex%2 == 0) v = true;
        if(this.vul == 2 && contractWinnerIndex%2 != 0) v = true;

        Contract result = Contract.Contract_of(contract.getLevel(), contract.getSuit(), d, v);
        return new Pair<>(contractWinnerIndex, result);
    }

    /**
     * Проверить, допустима ли заявка сейчас, не добавляя её в торговлю
     * @param b проверяемая заявка
     * @return true, если заявку можно сделать
     */
    public boolean canBid(BridgeBid b){
        if (b == null || this.isEnd()) return false;
        return this.checkBid(b);
    }

    /**
     * Сделать заявку
     * @param b заявка
     * @throws BiddingEndException аукцион закончился
     * @throws BiddingException неверная заявка
     */
    public void bid(BridgeBid b) throws BiddingEndException, BiddingException{
        if(this.isEnd()) throw new BiddingEndException();
        if(this.checkBid(b)) this.bids.add(b);
        else throw new BiddingException();
    }

    public int getFirst(){
        return first;
    }
    
    public int getVul() {
        return vul;
    }

    public ArrayList<BridgeBid> getBids() {
        return bids;
    }
}
