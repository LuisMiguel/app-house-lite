package com.apphouse.invoices.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.invoices.domain.model.PdfTextLine;
import com.apphouse.invoices.domain.service.InvoicePdfTextSupport.Fragment;
import com.apphouse.invoices.domain.service.InvoicePdfTextSupport.MoneyMatch;
import com.apphouse.invoices.domain.service.InvoicePdfTextSupport.Row;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class InvoicePdfTextSupportTest {

    @Test
    void buildsOrderedFragmentsAndRowsSkippingBlankLines() {
        assertThat(InvoicePdfTextSupport.toFragments(null)).isEmpty();
        assertThat(InvoicePdfTextSupport.toFragments(List.of(
                new PdfTextLine(1, 10, 10, "  ")))).isEmpty();

        List<Fragment> fragments = InvoicePdfTextSupport.toFragments(List.of(
                new PdfTextLine(2, 50, 100, "SEGUNDA"),
                new PdfTextLine(1, 80, 20, "DERECHA"),
                new PdfTextLine(1, 20, 20, "IZQUIERDA"),
                new PdfTextLine(1, 50, 30, "ABAJO")));

        assertThat(fragments).extracting(Fragment::original)
                .containsExactly("IZQUIERDA", "DERECHA", "ABAJO", "SEGUNDA");
        assertThat(fragments.get(0).plain()).isEqualTo("izquierda");
        assertThat(InvoicePdfTextSupport.toRows(null)).isEmpty();

        List<Row> rows = InvoicePdfTextSupport.toRows(fragments);
        assertThat(rows).hasSize(3);
        assertThat(rows.get(0).text()).isEqualTo("IZQUIERDA DERECHA");
        assertThat(rows.get(0).lowerText()).isEqualTo("izquierda derecha");
        assertThat(rows.get(1).text()).isEqualTo("ABAJO");
        assertThat(rows.get(2).page()).isEqualTo(2);
    }

    @Test
    void extractsBlocksAndValuesAroundLabels() {
        List<Fragment> fragments = InvoicePdfTextSupport.toFragments(List.of(
                new PdfTextLine(1, 50, 100, "DIRECCION DE SUMINISTRO:"),
                new PdfTextLine(1, 50, 110, "Calle 1"),
                new PdfTextLine(1, 50, 116, "Poblacion"),
                new PdfTextLine(1, 50, 122, "TITULAR:"),
                new PdfTextLine(1, 50, 130, "Otra"),
                new PdfTextLine(1, 200, 100, "TITULAR: Ana"),
                new PdfTextLine(1, 200, 150, "NO DE CONTRATO"),
                new PdfTextLine(1, 200, 160, "CONTRATO-1")));

        String block = InvoicePdfTextSupport.extractBlockBelow(
                fragments, "direccion de suministro", false,
                plain -> plain.equals("titular:"));
        assertThat(block).isEqualTo("Calle 1, Poblacion");
        assertThat(InvoicePdfTextSupport.extractBlockBelow(
                fragments, "direccion de suministro", true,
                plain -> plain.equals("titular:"))).isEqualTo("Calle 1");
        assertThat(InvoicePdfTextSupport.extractBlockBelow(
                fragments, "inexistente", false, plain -> false)).isNull();
        assertThat(InvoicePdfTextSupport.extractBlockBelow(
                fragments, "titular", false, plain -> false)).isEqualTo("Ana");

        assertThat(InvoicePdfTextSupport.extractValueAfterLabel(
                fragments, "titular")).isEqualTo("Ana");
        assertThat(InvoicePdfTextSupport.extractValueAfterLabel(
                fragments, "no de contrato")).isEqualTo("CONTRATO-1");
        assertThat(InvoicePdfTextSupport.extractValueAfterLabel(
                fragments, "inexistente")).isNull();
        assertThat(InvoicePdfTextSupport.findLabel(fragments, "no de contrato")).isNotNull();
        assertThat(InvoicePdfTextSupport.findLabel(fragments, "inexistente")).isNull();
    }

    @Test
    void parsesSpanishNumbersMoneyPercentagesUnitsAndIntegers() {
        assertThat(InvoicePdfTextSupport.parseDecimal("1.234,56 €"))
                .isEqualByComparingTo("1234.56");
        assertThat(InvoicePdfTextSupport.parseDecimal("-12,34"))
                .isEqualByComparingTo("-12.34");
        assertThat(InvoicePdfTextSupport.parseDecimal("21%")).isEqualByComparingTo("21");
        assertThat(InvoicePdfTextSupport.parseDecimal("10 m³")).isEqualByComparingTo("10");
        assertThat(InvoicePdfTextSupport.parseDecimal("2,5 kW")).isEqualByComparingTo("2.5");
        assertThat(InvoicePdfTextSupport.parseDecimal("1.234,56 EUR"))
                .isEqualByComparingTo("1234.56");
        assertThat(InvoicePdfTextSupport.parseDecimal("no")).isNull();
        assertThat(InvoicePdfTextSupport.parseDecimal(" ")).isNull();
        assertThat(InvoicePdfTextSupport.parseDecimal(null)).isNull();

        assertThat(InvoicePdfTextSupport.parseInteger("Días: 31")).isEqualTo(31);
        assertThat(InvoicePdfTextSupport.parseInteger("sin numero")).isNull();
        assertThat(InvoicePdfTextSupport.parseInteger(null)).isNull();

        assertThat(InvoicePdfTextSupport.lastMoney("Total 1.234,56 € y 12,30 EUR"))
                .get()
                .extracting(MoneyMatch::amount)
                .isEqualTo(new BigDecimal("12.30"));
        assertThat(InvoicePdfTextSupport.lastMoney("sin importe")).isEmpty();
        assertThat(InvoicePdfTextSupport.MONEY_IN_TEXT.matcher("10,00 €").find()).isTrue();
        assertThat(InvoicePdfTextSupport.MONEY_FRAGMENT.matcher("10,00 €").matches()).isTrue();
        assertThat(InvoicePdfTextSupport.QUANTITY_UNIT
                .matcher("18 kWh").find()).isTrue();
        assertThat(InvoicePdfTextSupport.UNIT_PRICE
                .matcher("0,163604 €/kWh").find()).isTrue();
        assertThat(InvoicePdfTextSupport.PERCENT.matcher("21%").find()).isTrue();
    }

    @Test
    void matchesUnicodeUnitsAndMoneyFlags() {
        assertThat(InvoicePdfTextSupport.QUANTITY_UNIT.matcher("3 DÍAS").find()).isTrue();
        assertThat(InvoicePdfTextSupport.QUANTITY_UNIT.matcher("3 días").find()).isTrue();
        assertThat(InvoicePdfTextSupport.QUANTITY_UNIT.matcher("1 Día").find()).isTrue();
        assertThat(InvoicePdfTextSupport.QUANTITY_UNIT.matcher("2 dias").find()).isTrue();
        assertThat(InvoicePdfTextSupport.QUANTITY_UNIT.matcher("5 kWh").find()).isTrue();
        assertThat(InvoicePdfTextSupport.QUANTITY_UNIT.matcher("5 kW").find()).isTrue();
        assertThat(InvoicePdfTextSupport.QUANTITY_UNIT.matcher("3 DÍAX").find()).isFalse();

        assertThat(InvoicePdfTextSupport.MONEY_IN_TEXT.matcher("10,00 €").find()).isTrue();
        assertThat(InvoicePdfTextSupport.MONEY_IN_TEXT.matcher("10,00 EUR").find()).isTrue();
        assertThat(InvoicePdfTextSupport.MONEY_IN_TEXT.matcher("10,00 eur").find()).isTrue();
        assertThat(InvoicePdfTextSupport.MONEY_FRAGMENT.matcher("10,00 €").matches()).isTrue();
        assertThat(InvoicePdfTextSupport.MONEY_FRAGMENT.matcher("10,00 EUR").matches()).isTrue();
        assertThat(InvoicePdfTextSupport.MONEY_FRAGMENT.matcher("10,00 eur").matches()).isTrue();
    }

    @Test
    void parsesSpanishDatesAndTextHelpers() {
        assertThat(InvoicePdfTextSupport.parseDate("18/09/2026"))
                .isEqualTo(LocalDate.of(2026, 9, 18));
        assertThat(InvoicePdfTextSupport.parseDate("18 de septiembre de 2026"))
                .isEqualTo(LocalDate.of(2026, 9, 18));
        assertThat(InvoicePdfTextSupport.parseDate("invalida")).isNull();
        assertThat(InvoicePdfTextSupport.parseDate(" ")).isNull();
        assertThat(InvoicePdfTextSupport.parseDate(null)).isNull();
        assertThat(InvoicePdfTextSupport.extractDates(
                "Periodo del 01/08/2026 al 13/09/2026"))
                .containsExactly(LocalDate.of(2026, 8, 1), LocalDate.of(2026, 9, 13));
        assertThat(InvoicePdfTextSupport.extractDates(null)).isEmpty();

        assertThat(InvoicePdfTextSupport.afterColon("Clave: valor")).isEqualTo("valor");
        assertThat(InvoicePdfTextSupport.afterColon("Clave:")).isNull();
        assertThat(InvoicePdfTextSupport.afterColon("Sin dos puntos")).isNull();
        assertThat(InvoicePdfTextSupport.plainLower("Nº N° Nª  ÁRBOL   Ñandú"))
                .isEqualTo("no no na arbol nandu");
        assertThat(InvoicePdfTextSupport.plainLower(null)).isEmpty();
        assertThat(InvoicePdfTextSupport.canonical("Nº de Factura: 12-AB")).isEqualTo("nodefactura12ab");
        assertThat(InvoicePdfTextSupport.collapseSpaces("  Calle\u00A0Ejemplo   1 "))
                .isEqualTo("Calle Ejemplo 1");
        assertThat(InvoicePdfTextSupport.collapseSpaces("   ")).isNull();
        assertThat(InvoicePdfTextSupport.collapseSpaces(null)).isNull();
    }
}
