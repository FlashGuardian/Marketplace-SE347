package com.marketplace.admin.dto;

/** UC22: số liệu tổng quan cho Admin. */
public record AdminStatisticsResponse(
        Users users,
        Products products,
        Orders orders,
        Reports reports
) {
    public record Users(long total, long active, long locked) {
    }

    public record Products(long total, long selling, long held, long sold, long hidden, long removed) {
    }

    public record Orders(
            long total, long pending, long confirmed, long shipping, long completed, long rejected,
            long cancelled, long completedRevenue
    ) {
    }

    public record Reports(long total, long pending, long resolved) {
    }
}
