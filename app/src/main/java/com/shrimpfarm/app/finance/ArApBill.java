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
    public final long preferredReceiveAccountId;

    public ArApBill(Direction direction, ArApSettlementRules.Source source, long id, long counterpartyId,
                    String counterpartyName, String date, double amount, long preferredReceiveAccountId) {
        this.direction = direction;
        this.source = source;
        this.id = id;
        this.counterpartyId = counterpartyId;
        this.counterpartyName = counterpartyName;
        this.date = date;
        this.amount = amount;
        this.preferredReceiveAccountId = preferredReceiveAccountId;
    }
}
