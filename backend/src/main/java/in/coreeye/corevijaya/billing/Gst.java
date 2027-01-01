package in.coreeye.corevijaya.billing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import in.coreeye.corevijaya.billing.BillingModels.BillLineView;
import in.coreeye.corevijaya.billing.BillingModels.TaxRow;

/** Splits an amount that includes tax over the GST rates of a bill. A discount or credit lowers every rate in proportion. */
final class Gst {

    /** Charges of a bill at one rate: value without tax, and the tax. */
    record Sum(BigDecimal amount, BigDecimal tax) {
        Sum plus(BigDecimal a, BigDecimal t) {
            return new Sum(amount.add(a), tax.add(t));
        }

        BigDecimal total() {
            return amount.add(tax);
        }
    }

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private Gst() {
    }

    static Map<BigDecimal, Sum> sums(List<BillLineView> lines) {
        Map<BigDecimal, Sum> sums = new TreeMap<>();
        lines.forEach(l -> sums.merge(l.gstRate(), new Sum(l.amount(), l.taxAmount()), (x, y) -> x.plus(y.amount(), y.tax())));
        return sums;
    }

    /** {@code value} includes tax. The rows add up to it exactly. */
    static List<TaxRow> rows(Map<BigDecimal, Sum> sums, BigDecimal value) {
        BigDecimal whole = sums.values().stream().map(Sum::total).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<TaxRow> rows = new ArrayList<>();
        if (whole.signum() == 0) {
            return rows;
        }
        boolean full = whole.compareTo(value) == 0;
        BigDecimal left = value;
        int i = 0;
        for (var e : sums.entrySet()) {
            BigDecimal rate = e.getKey();
            BigDecimal total = ++i == sums.size() ? left
                    : value.multiply(e.getValue().total()).divide(whole, 2, RoundingMode.HALF_UP);
            left = left.subtract(total);
            BigDecimal taxable = full ? e.getValue().amount()
                    : total.multiply(HUNDRED).divide(HUNDRED.add(rate), 2, RoundingMode.HALF_UP);
            BigDecimal tax = total.subtract(taxable);
            BigDecimal cgst = tax.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
            rows.add(new TaxRow(rate, taxable, cgst, tax.subtract(cgst), total));
        }
        return rows;
    }
}
