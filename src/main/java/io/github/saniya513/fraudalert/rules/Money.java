package io.github.saniya513.fraudalert.rules;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Formats amounts for rule messages, such as $10,000.00. */
final class Money {

    private Money() { }

    static String format(BigDecimal amount) {
        var format = new DecimalFormat("$#,##0.00", DecimalFormatSymbols.getInstance(Locale.CANADA));
        return format.format(amount.setScale(2, RoundingMode.HALF_EVEN));
    }

    static BigDecimal sum(Iterable<BigDecimal> amounts) {
        BigDecimal total = BigDecimal.ZERO;
        for (BigDecimal a : amounts) {
            total = total.add(a);
        }
        return total;
    }
}
