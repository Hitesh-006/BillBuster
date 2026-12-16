package com.billbuster.model;

/** Small enums used by the entities. */
public final class Enums {
    private Enums() {}

    public enum UtilityType { ELECTRICITY, WATER }

    /** Where the bill data came from. */
    public enum BillSource { OCR, MANUAL }

    public enum AlertType { SPIKE, DUE, LIMIT, INFO }
}
