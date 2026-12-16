import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

/**
 * Pure Java temperature conversion engine for Celsius, Fahrenheit, and Kelvin.
 * Can also be run directly in the terminal as an interactive CLI prompt.
 */
public class TemperatureConverter {

    public static final double ABSOLUTE_ZERO_C = -273.15;
    private static final double EPSILON = 1e-9;

    public enum Unit {
        C("Celsius", "\u00B0C"),
        F("Fahrenheit", "\u00B0F"),
        K("Kelvin", "K");

        public final String label;
        public final String symbol;

        Unit(String label, String symbol) {
            this.label = label;
            this.symbol = symbol;
        }
    }

    public record ConvertedOutput(
        Unit unit,
        String label,
        String symbol,
        double value,
        String formatted,
        String formula
    ) {}

    public record ConversionResult(
        Unit inputUnit,
        double inputValue,
        String inputFormatted,
        double celsius,
        double fahrenheit,
        double kelvin,
        List<ConvertedOutput> others,
        String condition,
        String tone
    ) {}

    public static Unit normalizeUnit(String rawUnit) {
        if (rawUnit == null || rawUnit.isBlank()) {
            throw new IllegalArgumentException("Unit is required (Celsius, Fahrenheit, or Kelvin).");
        }
        String key = rawUnit.trim().toLowerCase(Locale.ROOT);
        return switch (key) {
            case "c", "\u00B0c", "celsius" -> Unit.C;
            case "f", "\u00B0f", "fahrenheit" -> Unit.F;
            case "k", "kelvin" -> Unit.K;
            default -> throw new IllegalArgumentException(
                "Unsupported unit \"" + rawUnit + "\". Use Celsius (C), Fahrenheit (F), or Kelvin (K)."
            );
        };
    }

    public static double parseTemperature(String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            throw new IllegalArgumentException("Please enter a valid numeric temperature value.");
        }
        try {
            double val = Double.parseDouble(rawValue.trim());
            if (!Double.isFinite(val)) {
                throw new IllegalArgumentException("Temperature must be a finite number.");
            }
            return val;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Please enter a valid numeric temperature value.");
        }
    }

    public static double roundClean(double value) {
        double rounded = BigDecimal.valueOf(value)
            .setScale(4, RoundingMode.HALF_UP)
            .doubleValue();
        return rounded == 0.0 ? 0.0 : rounded;
    }

    public static String formatNumber(double value) {
        double clean = roundClean(value);
        if (clean == Math.rint(clean)) {
            return Long.toString((long) clean);
        }
        return BigDecimal.valueOf(clean).stripTrailingZeros().toPlainString();
    }

    private static String buildFormula(Unit from, Unit to, double value) {
        String v = formatNumber(value);
        if (from == Unit.C && to == Unit.F) return "(" + v + " \u00D7 9/5) + 32";
        if (from == Unit.C && to == Unit.K) return v + " + 273.15";
        if (from == Unit.F && to == Unit.C) return "(" + v + " \u2212 32) \u00D7 5/9";
        if (from == Unit.F && to == Unit.K) return "(" + v + " \u2212 32) \u00D7 5/9 + 273.15";
        if (from == Unit.K && to == Unit.C) return v + " \u2212 273.15";
        if (from == Unit.K && to == Unit.F) return "(" + v + " \u2212 273.15) \u00D7 9/5 + 32";
        return v;
    }

    private static String[] classify(double celsius) {
        if (celsius <= -273.14) return new String[] { "Absolute Zero", "cryo" };
        if (celsius < -20) return new String[] { "Deep Freeze", "cryo" };
        if (celsius <= 0) return new String[] { "Freezing", "cold" };
        if (celsius < 16) return new String[] { "Cool", "cool" };
        if (celsius <= 28) return new String[] { "Comfortable / Room Temp", "mild" };
        if (celsius < 45) return new String[] { "Warm / Hot", "warm" };
        if (celsius < 100) return new String[] { "Very Hot", "hot" };
        if (Math.abs(celsius - 100.0) < 1e-6) return new String[] { "Boiling Point", "hot" };
        return new String[] { "Superheated", "extreme" };
    }

    public static ConversionResult convert(double value, Unit unit) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("Temperature must be a finite number.");
        }
        if (unit == null) {
            throw new IllegalArgumentException("Unit is required.");
        }

        double rawC = switch (unit) {
            case C -> value;
            case F -> (value - 32.0) * 5.0 / 9.0;
            case K -> value - 273.15;
        };

        if (rawC < ABSOLUTE_ZERO_C - EPSILON) {
            throw new IllegalArgumentException(
                "Temperature cannot be below absolute zero (-273.15 \u00B0C / -459.67 \u00B0F / 0 K)."
            );
        }

        double c = roundClean(unit == Unit.C ? value : rawC);
        double f = roundClean(unit == Unit.F ? value : (rawC * 9.0 / 5.0) + 32.0);
        double k = roundClean(unit == Unit.K ? value : rawC + 273.15);

        List<ConvertedOutput> others = new ArrayList<>(2);
        for (Unit target : Unit.values()) {
            if (target == unit) continue;
            double convertedVal = switch (target) {
                case C -> c;
                case F -> f;
                case K -> k;
            };
            others.add(new ConvertedOutput(
                target,
                target.label,
                target.symbol,
                convertedVal,
                formatNumber(convertedVal) + " " + target.symbol,
                buildFormula(unit, target, value)
            ));
        }

        String[] info = classify(c);
        double cleanInput = roundClean(value);
        return new ConversionResult(
            unit,
            cleanInput,
            formatNumber(cleanInput) + " " + unit.symbol,
            c,
            f,
            k,
            others,
            info[0],
            info[1]
        );
    }

    public static ConversionResult convert(String rawValue, String rawUnit) {
        return convert(parseTemperature(rawValue), normalizeUnit(rawUnit));
    }

    public static void main(String[] args) {
        System.out.println("=== Temperature Converter (Celsius / Fahrenheit / Kelvin) ===");
        try (Scanner scanner = new Scanner(System.in)) {
            while (true) {
                System.out.print("\nEnter temperature value: ");
                if (!scanner.hasNextLine()) break;
                String rawVal = scanner.nextLine();

                System.out.print("Enter original unit (C / Celsius, F / Fahrenheit, K / Kelvin): ");
                if (!scanner.hasNextLine()) break;
                String rawUnit = scanner.nextLine();

                try {
                    ConversionResult res = convert(rawVal, rawUnit);
                    System.out.println("\nInput: " + res.inputFormatted() + " (" + res.condition() + ")");
                    for (ConvertedOutput out : res.others()) {
                        System.out.println("  -> " + out.label() + ": " + out.formatted());
                    }
                } catch (IllegalArgumentException ex) {
                    System.out.println("\nError: " + ex.getMessage());
                }

                System.out.print("\nConvert another? (y/N): ");
                if (!scanner.hasNextLine()) break;
                String again = scanner.nextLine().trim().toLowerCase(Locale.ROOT);
                if (!again.equals("y") && !again.equals("yes")) break;
            }
        }
    }
}
