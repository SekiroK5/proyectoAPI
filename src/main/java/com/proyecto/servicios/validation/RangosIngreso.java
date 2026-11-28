package com.proyecto.servicios.validation;

import java.math.BigDecimal;
import java.util.List;

/**
 * Rangos de ingreso mensual del registro: de $1 a $100,000 en tramos de $10,000 y uno final "Más de $100,000".
 * Cada rango se identifica por su tope; el ingreso real que declara el cliente debe caer dentro del rango elegido.
 */
public final class RangosIngreso {

    /** Tope del ultimo rango ("Más de $100,000"): no tiene limite superior. */
    public static final BigDecimal TOPE_ABIERTO = new BigDecimal("1000000.00");

    public static final List<BigDecimal> TOPES = List.of(
            new BigDecimal("10000.00"), new BigDecimal("20000.00"), new BigDecimal("30000.00"), new BigDecimal("40000.00"),
            new BigDecimal("50000.00"), new BigDecimal("60000.00"), new BigDecimal("70000.00"), new BigDecimal("80000.00"),
            new BigDecimal("90000.00"), new BigDecimal("100000.00"), TOPE_ABIERTO);

    private RangosIngreso() {
    }

    public static boolean esRango(BigDecimal tope) {
        return tope != null && TOPES.stream().anyMatch(t -> t.compareTo(tope) == 0);
    }

    /** Ingreso minimo del rango: $1 en el primero y el tope anterior + $1 en los demas. */
    public static BigDecimal minimo(BigDecimal tope) {
        if (tope.compareTo(TOPE_ABIERTO) == 0) {
            return new BigDecimal("100001.00");
        }
        return tope.compareTo(TOPES.get(0)) == 0 ? BigDecimal.ONE : tope.subtract(new BigDecimal("9999.00"));
    }

    /** true si el ingreso cae dentro del rango (el ultimo rango no tiene tope). */
    public static boolean dentro(BigDecimal tope, BigDecimal ingreso) {
        if (!esRango(tope) || ingreso == null) {
            return false;
        }
        boolean sobreMinimo = ingreso.compareTo(minimo(tope)) >= 0;
        return sobreMinimo && (tope.compareTo(TOPE_ABIERTO) == 0 || ingreso.compareTo(tope) <= 0);
    }
}
