package cl.maestros.catalogo.service;

import cl.maestros.catalogo.dto.CoberturaResponse;
import cl.maestros.catalogo.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

// Zona de despacho: un circulo alrededor del local en La Serena (valores en application.properties).
@Service
public class CoberturaService {

    private static final double RADIO_TIERRA_KM = 6371;

    private final double latitudLocal;
    private final double longitudLocal;
    private final double radioKm;

    public CoberturaService(@Value("${app.cobertura.latitud}") double latitudLocal,
                            @Value("${app.cobertura.longitud}") double longitudLocal,
                            @Value("${app.cobertura.radio-km}") double radioKm) {
        this.latitudLocal = latitudLocal;
        this.longitudLocal = longitudLocal;
        this.radioKm = radioKm;
    }

    public CoberturaResponse revisar(Double latitud, Double longitud) {
        if (latitud == null || longitud == null) {
            throw ApiException.invalido("Debes indicar latitud y longitud.");
        }
        if (latitud < -90 || latitud > 90 || longitud < -180 || longitud > 180) {
            throw ApiException.invalido("Las coordenadas no son validas.");
        }
        double distancia = distanciaKm(latitudLocal, longitudLocal, latitud, longitud);
        double redondeada = Math.round(distancia * 10) / 10.0;
        return new CoberturaResponse(distancia <= radioKm, redondeada, radioKm, latitudLocal, longitudLocal);
    }

    // Distancia en linea recta entre dos coordenadas (formula de Haversine)
    static double distanciaKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double h = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(dLng / 2), 2);
        return 2 * RADIO_TIERRA_KM * Math.asin(Math.sqrt(h));
    }
}
