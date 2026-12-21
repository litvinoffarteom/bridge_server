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
    private final ArrayList<BridgeBid> bids = new ArrayList<>();
    public Auction(){}

    /**
     * Проверка, закончился ли уже аукцион
     * @return true - да, false - нет
     */
    public boolean isEnd(){
        int size = this.bids.size();
        if (size < 4) return false;
        return this.bids.stream().skip(size - 3).allMatch((BridgeBid p) -> p instanceof BridgePass);
    }
    /**
     * Определяет последнюю значащую заявку
     * @return последняя значащая заявка или null, если нет
     */
    public BridgeBid lastCall(){
        for(int i = bids.size() - 1; i >= 0; i--){
            BridgeBid bid = this.bids.get(i);
            if(!(bid instanceof BridgePass)) return bid;
        }
        return null;
    }

    /**
     * Определяет последнюю значащую заявку
     * @return последняя значащая заявка или null, если нет
     */
    public BridgeBidContract lastContract(){
        for(int i = bids.size() - 1; i >= 0; i--){
            BridgeBid bid = this.bids.get(i);
            if(bid instanceof BridgeBidContract) return (BridgeBidContract)bid;
        }
        return null;
    }

    /**
     * Определяет последнюю значащую заявку и возвращает её индекс
     * @return индекс значащей заявки, или -1, если её нет
     */
    public int lastCallIndex(){
        for(int i = bids.size() - 1; i >= 0; i--){
            BridgeBid bid = this.bids.get(i);
            if(!(bid instanceof BridgePass)) return i;
        }
        return -1;
    }
    /**
     * Проверка валидности заявки без учета возможного окончания аукциона
     * @param bid проверяемая заявка
     * @return да/нет
     */
    private boolean checkBid(BridgeBid bid){
        if(bid instanceof BridgePass) return true;
        if(bid instanceof BridgeDouble){
            if(!(this.lastCall() instanceof BridgeBidContract))return false;
            int index = this.lastCallIndex();
            int size = this.bids.size();
            return (size - index - 1)%2 == 0;
        }

        if(bid instanceof BridgeRedouble){
            if(!(this.lastCall() instanceof BridgeDouble))return false;
            int index = this.lastCallIndex();
            int size = this.bids.size();
            return (size - index - 1)%2 == 0;
        }
        if(bid instanceof BridgeBidContract){
            BridgeBidContract contract = (BridgeBidContract)bid;
            if(!contract.isValid()) return false;
            BridgeBidContract lastContract = this.lastContract();
            if(lastContract == null) return true;
            return contract.compareTo(this.lastContract()) > 0;
        }
        return false;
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
}
