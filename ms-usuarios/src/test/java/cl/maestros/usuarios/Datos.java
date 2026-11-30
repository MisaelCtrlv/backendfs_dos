package cl.maestros.usuarios;

import cl.maestros.usuarios.model.Rol;
import cl.maestros.usuarios.model.Usuario;
import org.springframework.test.util.ReflectionTestUtils;

// Objetos de prueba. Rol e id no tienen setter (los pone la base), por eso se asignan por reflexion.
public final class Datos {

    private Datos() {
    }

    public static Rol rol(int id, String nombre) {
        Rol rol = new Rol();
        ReflectionTestUtils.setField(rol, "id", (short) id);
        ReflectionTestUtils.setField(rol, "nombre", nombre);
        return rol;
    }

    public static Usuario usuario(int id, String correo, String rol, String hash) {
        Usuario u = new Usuario();
        ReflectionTestUtils.setField(u, "id", id);
        u.setNombre("Camila");
        u.setApellidos("Soto Reyes");
        u.setCorreo(correo);
        u.setPasswordHash(hash);
        u.setRol(rol(1, rol));
        return u;
    }
}
