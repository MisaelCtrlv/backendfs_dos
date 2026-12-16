package cl.maestros.catalogo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cl.maestros.catalogo.dto.CoberturaResponse;
import cl.maestros.catalogo.exception.ApiException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class CoberturaServiceTest {

    private final CoberturaService servicio = new CoberturaService(-29.9045, -71.2489, 10);

    @Test
    @DisplayName("Una obra cercana al local esta dentro de la zona")
    void dentro() {
        CoberturaResponse r = servicio.revisar(-29.91, -71.24);

        assertTrue(r.dentro());
        assertTrue(r.distanciaKm() < 2);
        assertEquals(10, r.radioKm());
    }

    @Test
    @DisplayName("Ovalle queda fuera de la zona de despacho")
    void fuera() {
        CoberturaResponse r = servicio.revisar(-30.6036, -71.1996);

        assertFalse(r.dentro());
        assertTrue(r.distanciaKm() > 70);
    }

    @Test
    @DisplayName("Sin coordenadas o con coordenadas imposibles responde 400")
    void invalidas() {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> servicio.revisar(null, -71.0)).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> servicio.revisar(-95.0, -71.0)).getStatus());
    }

    @Test
    @DisplayName("La distancia al mismo punto es cero")
    void distanciaCero() {
        assertEquals(0, CoberturaService.distanciaKm(-29.9, -71.2, -29.9, -71.2), 0.0001);
    }
}
