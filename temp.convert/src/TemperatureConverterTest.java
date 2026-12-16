/**
 * Self-contained Java test suite for TemperatureConverter.
 * Run with: java -ea -cp out TemperatureConverterTest
 */
public class TemperatureConverterTest {

    public static void main(String[] args) {
        testPromptExample25Celsius();
        testFahrenheitConversions();
        testKelvinConversions();
        testUnitAliases();
        testInvalidInputsAndAbsoluteZero();
        System.out.println("All 5 Java unit tests passed.");
    }

    private static void testPromptExample25Celsius() {
        var res = TemperatureConverter.convert("25", "C");
        assert res.inputUnit() == TemperatureConverter.Unit.C;
        assert res.fahrenheit() == 77.0 : "Expected 77 F, got " + res.fahrenheit();
        assert res.kelvin() == 298.15 : "Expected 298.15 K, got " + res.kelvin();
        assert res.others().size() == 2;
        assert res.others().get(0).formatted().equals("77 \u00B0F");
        assert res.others().get(1).formatted().equals("298.15 K");
    }

    private static void testFahrenheitConversions() {
        var boiling = TemperatureConverter.convert("212", "Fahrenheit");
        assert boiling.celsius() == 100.0;
        assert boiling.kelvin() == 373.15;

        var crossover = TemperatureConverter.convert("-40", "F");
        assert crossover.celsius() == -40.0;
        assert crossover.kelvin() == 233.15;
    }

    private static void testKelvinConversions() {
        var absZero = TemperatureConverter.convert("0", "Kelvin");
        assert absZero.celsius() == -273.15;
        assert absZero.fahrenheit() == -459.67;
        assert absZero.condition().equals("Absolute Zero");
    }

    private static void testUnitAliases() {
        assert TemperatureConverter.normalizeUnit("celsius") == TemperatureConverter.Unit.C;
        assert TemperatureConverter.normalizeUnit(" \u00B0f ") == TemperatureConverter.Unit.F;
        assert TemperatureConverter.normalizeUnit("K") == TemperatureConverter.Unit.K;
    }

    private static void testInvalidInputsAndAbsoluteZero() {
        assertThrows(() -> TemperatureConverter.convert("", "C"));
        assertThrows(() -> TemperatureConverter.convert("abc", "C"));
        assertThrows(() -> TemperatureConverter.convert("25", "Rankine"));
        assertThrows(() -> TemperatureConverter.convert("-273.16", "C"));
        assertThrows(() -> TemperatureConverter.convert("-460", "F"));
        assertThrows(() -> TemperatureConverter.convert("-0.1", "K"));
    }

    private static void assertThrows(Runnable action) {
        try {
            action.run();
            throw new AssertionError("Expected IllegalArgumentException to be thrown");
        } catch (IllegalArgumentException expected) {
            // Expected
        }
    }
}
