package cl.maestros.usuarios.config;

import cl.maestros.usuarios.dto.Validaciones;
import cl.maestros.usuarios.model.Usuario;
import cl.maestros.usuarios.repository.RolRepository;
import cl.maestros.usuarios.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

// Crea las cuentas de prueba (una por rol) si todavia no existen.
// Las contrasenas NO estan en el codigo: vienen del archivo .env (SEED_*_PASSWORD), que no se sube a Git.
// Si una variable esta vacia, esa cuenta no se crea. Se guardan con BCrypt.
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UsuarioRepository usuarios;
    private final RolRepository roles;
    private final PasswordEncoder encoder;
    private final String claveAdmin;
    private final String claveVendedor;
    private final String claveContratista;
    private final String claveCliente;

    public DataSeeder(UsuarioRepository usuarios, RolRepository roles, PasswordEncoder encoder,
                      @Value("${app.seed.admin-password:}") String claveAdmin,
                      @Value("${app.seed.vendedor-password:}") String claveVendedor,
                      @Value("${app.seed.contratista-password:}") String claveContratista,
                      @Value("${app.seed.cliente-password:}") String claveCliente) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.encoder = encoder;
        this.claveAdmin = claveAdmin;
        this.claveVendedor = claveVendedor;
        this.claveContratista = claveContratista;
        this.claveCliente = claveCliente;
    }

    @Override
    public void run(String... args) {
        crearSiNoExiste("Administrador", "Los Maestros", "admin@maestros.cl", claveAdmin, "admin");
        crearSiNoExiste("Valentina", "Rojas Pinto", "vendedor@maestros.cl", claveVendedor, "vendedor");
        crearSiNoExiste("Carlos", "Maturana Diaz", "contratista@maestros.cl", claveContratista, "contratista");
        crearSiNoExiste("Camila", "Soto Reyes", "cliente@maestros.cl", claveCliente, "cliente");
    }

    private void crearSiNoExiste(String nombre, String apellidos, String correo, String clave, String rol) {
        if (usuarios.existsByCorreo(correo)) {
            return;
        }
        if (clave == null || clave.isBlank()) {
            log.warn("No se creo {}: falta su contrasena en .env (SEED_{}_PASSWORD).", correo, rol.toUpperCase());
            return;
        }
        if (!clave.matches(Validaciones.CLAVE_FUERTE)) {
            log.warn("No se creo {}: su contrasena de .env no cumple la regla de contrasena fuerte.", correo);
            return;
        }
        Usuario u = new Usuario();
        u.setNombre(nombre);
        u.setApellidos(apellidos);
        u.setCorreo(correo);
        u.setPasswordHash(encoder.encode(clave));
        u.setRol(roles.findByNombre(rol)
                .orElseThrow(() -> new IllegalStateException("Falta el rol '" + rol + "'. Ejecuta sql/02_datos.sql.")));
        usuarios.save(u);
        log.info("Usuario de prueba creado: {} ({})", correo, rol);
    }
}
