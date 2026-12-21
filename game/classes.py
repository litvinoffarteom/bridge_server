from dataclasses import dataclass

from game.exceptions import (
    BiddingEndException,
    BiddingException,
    DoubleValueException,
    TrickCountException,
)


class Card:
    def __init__(self, cost: int, suit: int) -> None:
        self.cost = cost
        self.suit = suit

    def __repr__(self) -> str:
        return str(self.cost) + ("C" if self.suit == 0 else "D" if self.suit == 1 else "H" if self.suit == 2 else "S")

class Pass:
    pass

class Double:
    pass

class Redouble:
    pass

@dataclass(frozen=True)
class BidContract:
    level: int
    suit: int
    def __gt__(self, other):
        return self.level*5 + self.suit > other.level*5 + other.suit
    def is_valid(self):
        return 0 <= self.suit <= 4 and 1 <= self.level <= 7

class Contract:
    def __init__(self, level: int, suit: int, double: int, vul: bool) -> None:
        self.level = level
        self.suit = suit
        self.double = double
        self.vul = vul

    def process_cost(self, tricks: int) -> int:
        """Посчитать стоимость контракта

        Args:
            tricks (int): количество взятых взяток

        Raises:
            DoubleValueException: Значение контры невозможное(не входит в [0, 1, 2])
            TrickCountException: Невозможное количество взяток(меньше 0 или больше 13)

        Returns:
            int: _description_
        """
        if self.double not in [0, 1, 2]:
            raise DoubleValueException()
        if not (0 <= tricks <= 13):
            raise TrickCountException()

        # undertricks

        if tricks < 6 + self.level:
            undertricks = 6 + self.level - tricks
            if self.vul:
                match self.double:
                    case 0:
                        return -100 * undertricks
                    case 1:
                        return -(200 + 300 * (undertricks - 1))
                    case 2:
                        return -(400 + 600 * (undertricks - 1))
            else:
                match self.double:
                    case 0:
                        return -50 * undertricks
                    case 1:
                        return -(
                            100
                            + 200 * (undertricks - 1)
                            + 100 * max(0, undertricks - 3)
                        )
                    case 2:
                        return -(
                            200
                            + 400 * (undertricks - 1)
                            + 200 * max(0, undertricks - 3)
                        )

        # exact

        cost_of_suit = 20 if self.suit in [0, 1] else 30

        cost = cost_of_suit * self.level + (10 if self.suit == 4 else 0)

        if self.double == 1:
            cost *= 2
        if self.double == 2:
            cost *= 4

        if self.level == 6:
            if self.vul:
                cost += 750
            else:
                cost += 500
        elif self.level == 7:
            if self.vul:
                cost += 1500
            else:
                cost += 1000
        elif cost >= 100:
            if self.vul:
                cost += 500
            else:
                cost += 300
        else:
            cost += 50

        if self.double == 1:
            cost += 50
        if self.double == 2:
            cost += 100

        # overtricks

        if tricks > 6 + self.level:
            if self.double == 0:
                cost += cost_of_suit * (tricks - 6 - self.level)
            elif self.double == 1:
                if self.vul:
                    cost += 200 * (tricks - 6 - self.level)
                else:
                    cost += 100 * (tricks - 6 - self.level)
            elif self.double == 2:
                if self.vul:
                    cost += 400 * (tricks - 6 - self.level)
                else:
                    cost += 200 * (tricks - 6 - self.level)

        return cost


class Trick:
    first: int
    current: int
    cards: list[Card]
    def __init__(self, first: int) -> None:
        self.first = first
        self.current = first
        self.cards = [None, None, None, None]  # type: ignore

    def winner(self, trump: int) -> int | None:
        """Определяет победителя взятки

        Args:
            trump (int): номер масти козыря, 4 - NT

        Returns:
            int | None: номер победителя 0 - 3
        """
        if None in self.cards:
            return None
        trump_cards = [
            (i, card) for i, card in enumerate(self.cards) if card.suit == trump
        ]
        if len(trump_cards) != 0:
            return max(trump_cards, key=lambda x: x[1].cost)[0]

        first_suit = self.cards[self.first].suit
        first_suit_cards = [
            (i, card) for i, card in enumerate(self.cards) if card.suit == first_suit
        ]
        return max(first_suit_cards, key=lambda x: x[1].cost)[0]

    def put_card(self, card: Card) -> bool:
        """Положить карту

        Args:
            card (Card): карта, которую нужно положить

        Returns:
            bool: True, если карта добавлена, False, если ошибка, например, нет пустых мест для карты
        """
        if None not in self.cards:
            return False
        self.cards[self.current] = card
        self.current = (self.current + 1) % 4
        return True

Bid = Pass | Double | Redouble | BidContract

class Auction:
    bids: list[Bid]

    def __init__(self):
        self.bids = []

    def is_end(self) -> bool:
        """Проверяет, закончился ли уже аукцион

        Returns:
            bool: True - да, False - нет
        """
        if len(self.bids)<=3:
            return False
        if len(self.bids) == 4 and len([item for item in self.bids if isinstance(item, Pass)]) == 4:
            return True
        return len([item for item in self.bids[-3:] if isinstance(item, Pass)]) == 3

    def last_call(self) -> Bid | None:
        """Определяет последнюю значащую заявку(не Pass)

        Returns:
            Bid | None: None, если заявок таких нет, Bid в противном случае
        """
        x = [item for item in self.bids[-min(len(self.bids), 4):] if not isinstance(item, Pass)]
        if len(x) < 1:
            return None
        return x[-1]

    def last_contract(self) -> BidContract | None:
        """Возвращает последний контракт(BidContract)

        Returns:
            BidContract | None: None, если нет контракта, BidContract в ином случае
        """
        x = [item for item in self.bids[-min(len(self.bids), 8):] if isinstance(item, BidContract)]
        if len(x) < 1:
             return None
        return x[-1]

    def bid_gt_last_contract(self, bid: BidContract) -> bool:
        """Больше ли контракт из аргумента, чем последний контракт

        Args:
            bid (BidContract): Контракт

        Returns:
            bool: Да/Нет
        """
        lc = self.last_contract()
        if lc is None:
            return True
        return bid > self.last_contract()

    def __check_bid(self, bid: Bid) -> bool:
        """Проверка, можно ли сейчас делать такую заявку, не учитывает, что аукцион мог закончиться

        Args:
            bid (Bid): Заявка

        Returns:
            bool: Да/Нет
        """
        if isinstance(bid, Pass): return True
        if isinstance(bid, Double) and isinstance(self.last_call(), BidContract): return True
        if isinstance(bid, Redouble) and isinstance(self.last_call(), Double): return True
        return isinstance(bid, BidContract) and bid.is_valid() and self.bid_gt_last_contract(bid)

    def bid(self, bid: Bid):
        """Сделать заявку

        Args:
            bid (Bid): Заявка

        Raises:
            BiddingEndException: Аукцион закончился
            BiddingException: Заявка неправильная
        """
        if self.is_end():
            raise BiddingEndException()
        if self.__check_bid(bid):
            self.bids.append(bid)
        else:
            raise BiddingException()
