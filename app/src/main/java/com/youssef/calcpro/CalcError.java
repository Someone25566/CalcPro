package com.youssef.calcpro;

/** A positioned error raised while parsing or evaluating an expression. */
final class CalcError extends Exception {

    final int pos;
    final int len;
    final String msg;

    CalcError(String msg, int pos, int len) {
        super(msg);
        this.msg = msg;
        this.pos = pos;
        this.len = len;
    }

    CalcError(String msg) {
        this(msg, -1, 0);
    }
}
