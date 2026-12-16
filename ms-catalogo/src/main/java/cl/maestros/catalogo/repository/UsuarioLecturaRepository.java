package cl.maestros.catalogo.repository;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

// Solo lectura de nombre y correo de la tabla usuarios (de ms-usuarios, misma base),
// para mostrar a quien corresponde cada fila del reporte de compras por cliente.
@Repository
public class UsuarioLecturaRepository {

    public record UsuarioResumen(Integer id, String nombre, String correo) {
    }

    private final NamedParameterJdbcTemplate jdbc;

    public UsuarioLecturaRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<Integer, UsuarioResumen> buscarPorIds(Collection<Integer> ids) {
        Map<Integer, UsuarioResumen> resultado = new HashMap<>();
        if (ids.isEmpty()) {
            return resultado;
        }
        jdbc.query("select id_usuario, nombre, apellidos, correo from usuarios where id_usuario in (:ids)",
                new MapSqlParameterSource("ids", ids),
                (RowCallbackHandler) fila -> {
                    Integer id = fila.getInt("id_usuario");
                    String nombre = (fila.getString("nombre") + " " + fila.getString("apellidos")).trim();
                    resultado.put(id, new UsuarioResumen(id, nombre, fila.getString("correo")));
                });
        return resultado;
    }
}
