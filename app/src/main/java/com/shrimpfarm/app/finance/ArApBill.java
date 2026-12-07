package com.shrimpfarm.app.finance;

/** Unified immutable AR/AP row built from tickets, seeds, salaries or incomes; no platform dependencies. */
public final class ArApBill {

    public enum Direction { PAYABLE, RECEIVABLE }

    public final Direction direction;
    public final ArApSettlementRules.Source source;
    public final long id;
    public final long counterpartyId;
    public final String counterpartyName;
    public final String date;
    public final double amount;
    /** Counterparty receive account pre-selected on the source document; 0 when unknown. */
    public final long preferredReceiveAccountId;
    /** Our own pay/receive account stored on the source document; 0 when not filled in yet. */
    public final long ownAccountId;
    /** Display-only goods details; empty/zero for sources without goods rows. */
    public final String carNo;
    public final double weight;
    public final double price;
    public final String specs;

    public ArApBill(Direction direction, ArApSettlementRules.Source source, long id, long counterpartyId,
                    String counterpartyName, String date, double amount, long preferredReceiveAccountId) {
        this(direction, source, id, counterpartyId, counterpartyName, date, amount,
                preferredReceiveAccountId, 0L, "", 0, 0, "");
    }

    public ArApBill(Direction direction, ArApSettlementRules.Source source, long id, long counterpartyId,
                    String counterpartyName, String date, double amount, long preferredReceiveAccountId,
                    String carNo, double weight, double price, String specs) {
        this(direction, source, id, counterpartyId, counterpartyName, date, amount,
                preferredReceiveAccountId, 0L, carNo, weight, price, specs);
    }

    public ArApBill(Direction direction, ArApSettlementRules.Source source, long id, long counterpartyId,
                    String counterpartyName, String date, double amount, long preferredReceiveAccountId,
                    long ownAccountId, String carNo, double weight, double price, String specs) {
        this.direction = direction;
        this.source = source;
        this.id = id;
        this.counterpartyId = counterpartyId;
        this.counterpartyName = counterpartyName;
        this.date = date;
        this.amount = amount;
        this.preferredReceiveAccountId = preferredReceiveAccountId;
        this.ownAccountId = ArApSettlementRules.accountOrZero(ownAccountId);
        this.carNo = carNo == null ? "" : carNo;
        this.weight = weight;
        this.price = price;
        this.specs = specs == null ? "" : specs;
    }
}
