package com.solitrack.api.service;

import static com.solitrack.api.model.EstadoSolicitud.*;

import com.solitrack.api.dto.Dtos.*;
import com.solitrack.api.model.*;
import com.solitrack.api.repository.*;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Reglas del caso 009D. Siguen a FlujoEstados.kt, pero aquí las impone el servidor. */
@Service
@Transactional
public class SolicitudService {

    private static final Set<EstadoSolicitud> FINALES = Set.of(CERRADA, CANCELADA);

    private final SolicitudRepository solicitudes;
    private final HistorialRepository historial;
    private final ComentarioRepository comentarios;
    private final UsuarioRepository usuarios;

    public SolicitudService(SolicitudRepository solicitudes, HistorialRepository historial,
                            ComentarioRepository comentarios, UsuarioRepository usuarios) {
        this.solicitudes = solicitudes;
        this.historial = historial;
        this.comentarios = comentarios;
        this.usuarios = usuarios;
    }

    // ---------- CONSULTAS ----------

    public List<Solicitud> delCliente(Usuario cliente) {
        return solicitudes.findByClienteIdOrderByFechaCreacionDescIdDesc(cliente.id);
    }

    public List<Solicitud> delTecnico(Usuario tecnico) {
        return solicitudes.findByTecnicoIdOrderByFechaCreacionDescIdDesc(tecnico.id);
    }

    public List<Solicitud> filtrar(Long clienteId, EstadoSolicitud estado, Prioridad prioridad, Long tecnicoId) {
        return solicitudes.filtrar(clienteId, estado, prioridad, tecnicoId);
    }

    public DetalleResponse detalle(Long id, Usuario usuario) {
        Solicitud s = buscar(id, usuario);
        List<Comentario> visibles = comentarios.findBySolicitudIdOrderByFechaAscIdAsc(id).stream()
            .filter(c -> !c.interno || usuario.rol != Rol.CLIENTE)
            .toList();
        return new DetalleResponse(s, historial.findBySolicitudIdOrderByFechaDescIdDesc(id), visibles);
    }

    // ---------- CLIENTE ----------

    public Solicitud crear(SolicitudRequest datos, Usuario cliente) {
        Solicitud s = new Solicitud();
        copiarDatos(datos, s);
        s.clienteId = cliente.id;
        s.fechaCreacion = System.currentTimeMillis();
        s.fechaActualizacion = s.fechaCreacion;
        solicitudes.save(s);
        // El id lo genera la base, por eso el código es único
        s.codigo = String.format(Locale.ROOT, "SOL-%04d", s.id);
        registrar(s, null, "Solicitud registrada", cliente);
        return s;
    }

    /** El cliente corrige sus datos solo mientras nadie la ha revisado. */
    public Solicitud editar(Long id, SolicitudRequest datos, Usuario cliente) {
        Solicitud s = buscar(id, cliente);
        exigirEstado(s, RECIBIDA);
        copiarDatos(datos, s);
        s.fechaActualizacion = System.currentTimeMillis();
        return s;
    }

    /** Vuelve al técnico si ya tenía uno; si no, a revisión. */
    public Solicitud responder(Long id, String texto, Usuario cliente) {
        Solicitud s = buscar(id, cliente);
        exigirEstado(s, PENDIENTE_INFORMACION);
        return cambiar(s, s.tecnicoId != null ? EN_PROCESO : EN_REVISION, "Enviar información", cliente, texto);
    }

    /** Queda registrado que el cliente está conforme; el cierre lo hace el administrador. */
    public Solicitud confirmar(Long id, Usuario cliente) {
        Solicitud s = buscar(id, cliente);
        exigirEstado(s, RESUELTA);
        return cambiar(s, RESUELTA, "Cliente confirma la resolución", cliente, null);
    }

    public Solicitud reabrir(Long id, String texto, Usuario cliente) {
        Solicitud s = buscar(id, cliente);
        exigirEstado(s, RESUELTA);
        return cambiar(s, EN_PROCESO, "Pedir reabrir", cliente, texto);
    }

    // ---------- ADMINISTRADOR ----------

    public Solicitud iniciarRevision(Long id, Usuario admin) {
        Solicitud s = buscar(id, admin);
        exigirEstado(s, RECIBIDA);
        return cambiar(s, EN_REVISION, "Iniciar revisión", admin, null);
    }

    public Solicitud clasificar(Long id, Categoria categoria, Usuario admin) {
        Solicitud s = buscar(id, admin);
        exigirNoFinal(s);
        s.categoria = categoria;
        return cambiar(s, s.estado, "Categoría: " + categoria.etiqueta(), admin, null);
    }

    public Solicitud priorizar(Long id, Prioridad prioridad, Usuario admin) {
        Solicitud s = buscar(id, admin);
        exigirNoFinal(s);
        if (s.prioridad == prioridad) return s;
        s.prioridad = prioridad;
        return cambiar(s, s.estado, "Prioridad: " + prioridad.etiqueta(), admin, null);
    }

    public Solicitud asignar(Long id, Long tecnicoId, Usuario admin) {
        Solicitud s = buscar(id, admin);
        exigirNoFinal(s);
        if (s.estado == RESUELTA) throw conflicto(s);
        Usuario tecnico = usuarios.findById(tecnicoId)
            .filter(u -> u.rol == Rol.TECNICO)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "El técnico no existe"));
        if (tecnicoId.equals(s.tecnicoId)) return s;
        String accion = (s.tecnicoId == null ? "Asignada a " : "Reasignada a ") + tecnico.nombre;
        s.tecnicoId = tecnico.id;
        return cambiar(s, ASIGNADA, accion, admin, null);
    }

    public Solicitud cerrar(Long id, Usuario admin) {
        Solicitud s = buscar(id, admin);
        exigirEstado(s, RESUELTA);
        return cambiar(s, CERRADA, "Cerrar solicitud", admin, null);
    }

    public Solicitud cancelar(Long id, String motivo, Usuario admin) {
        Solicitud s = buscar(id, admin);
        exigirNoFinal(s);
        return cambiar(s, CANCELADA, "Cancelar solicitud", admin, motivo);
    }

    // ---------- TÉCNICO ----------

    public Solicitud iniciarTrabajo(Long id, Usuario tecnico) {
        Solicitud s = buscar(id, tecnico);
        exigirEstado(s, ASIGNADA);
        return cambiar(s, EN_PROCESO, "Iniciar trabajo", tecnico, null);
    }

    public Solicitud resolver(Long id, String resolucion, Usuario tecnico) {
        Solicitud s = buscar(id, tecnico);
        exigirEstado(s, EN_PROCESO);
        return cambiar(s, RESUELTA, "Marcar resuelta", tecnico, resolucion);
    }

    // ---------- COMPARTIDAS ----------

    /** El administrador la pide al revisar; el técnico, mientras trabaja. */
    public Solicitud pedirInformacion(Long id, String texto, Usuario usuario) {
        Solicitud s = buscar(id, usuario);
        exigirEstado(s, usuario.rol == Rol.ADMINISTRADOR ? EN_REVISION : EN_PROCESO);
        return cambiar(s, PENDIENTE_INFORMACION, "Pedir información", usuario, texto);
    }

    public Comentario comentar(Long id, ComentarioRequest datos, Usuario usuario) {
        buscar(id, usuario);
        // Un cliente nunca crea comentarios internos, aunque lo pida
        boolean interno = datos.interno() && usuario.rol != Rol.CLIENTE;
        return guardarComentario(id, datos.texto(), interno, datos.evidenciaUri(), usuario);
    }

    public void eliminar(Long id, Usuario usuario) {
        Solicitud s = buscar(id, usuario);
        historial.deleteBySolicitudId(id);
        comentarios.deleteBySolicitudId(id);
        solicitudes.delete(s);
    }

    // ---------- INTERNAS ----------

    /** Cliente: solo las suyas. Técnico: solo las asignadas. Administrador: todas. */
    private Solicitud buscar(Long id, Usuario usuario) {
        Solicitud s = solicitudes.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "La solicitud no existe"));
        boolean permitido = switch (usuario.rol) {
            case CLIENTE -> usuario.id.equals(s.clienteId);
            case TECNICO -> usuario.id.equals(s.tecnicoId);
            case ADMINISTRADOR -> true;
        };
        if (!permitido) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes acceso a esta solicitud");
        return s;
    }

    private void copiarDatos(SolicitudRequest datos, Solicitud s) {
        String servicio = datos.servicio() == null ? "" : datos.servicio().trim();
        // Igual que en la app: solo Consulta y Otro no necesitan servicio
        boolean requiere = datos.categoria() != Categoria.CONSULTA && datos.categoria() != Categoria.OTRO;
        if (requiere && servicio.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica el servicio o sitio relacionado");
        }
        s.titulo = datos.titulo().trim();
        s.descripcion = datos.descripcion().trim();
        s.categoria = datos.categoria();
        s.servicio = servicio;
        s.evidenciaUri = datos.evidenciaUri();
    }

    private Solicitud cambiar(Solicitud s, EstadoSolicitud nuevo, String accion, Usuario usuario, String comentario) {
        EstadoSolicitud anterior = s.estado;
        s.estado = nuevo;
        s.fechaActualizacion = System.currentTimeMillis();
        registrar(s, anterior, accion, usuario);
        if (comentario != null) guardarComentario(s.id, comentario, false, null, usuario);
        return s;
    }

    private void registrar(Solicitud s, EstadoSolicitud anterior, String accion, Usuario usuario) {
        Historial h = new Historial();
        h.solicitudId = s.id;
        h.estadoAnterior = anterior;
        h.estadoNuevo = s.estado;
        h.accion = accion;
        h.usuarioNombre = usuario.nombre;
        h.usuarioRol = usuario.rol.etiqueta;
        h.fecha = System.currentTimeMillis();
        historial.save(h);
    }

    private Comentario guardarComentario(Long id, String texto, boolean interno, String evidenciaUri, Usuario autor) {
        Comentario c = new Comentario();
        c.solicitudId = id;
        c.autorNombre = autor.nombre;
        c.autorRol = autor.rol.etiqueta;
        c.texto = texto.trim();
        c.interno = interno;
        c.evidenciaUri = evidenciaUri;
        c.fecha = System.currentTimeMillis();
        return comentarios.save(c);
    }

    private void exigirEstado(Solicitud s, EstadoSolicitud esperado) {
        if (s.estado != esperado) throw conflicto(s);
    }

    private void exigirNoFinal(Solicitud s) {
        if (FINALES.contains(s.estado)) throw conflicto(s);
    }

    private ResponseStatusException conflicto(Solicitud s) {
        return new ResponseStatusException(HttpStatus.CONFLICT,
            "No se puede hacer esto con la solicitud en estado " + s.estado.etiqueta());
    }
}
