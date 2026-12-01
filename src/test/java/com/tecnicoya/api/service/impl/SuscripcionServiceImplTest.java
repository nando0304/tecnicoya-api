package com.tecnicoya.api.service.impl;
import com.tecnicoya.api.dao.IPlanSuscripcionDao;
import com.tecnicoya.api.dao.ISuscripcionDao;
import com.tecnicoya.api.dao.ITecnicoDao;
import com.tecnicoya.api.dto.request.SuscripcionRequest;
import com.tecnicoya.api.dto.response.SuscripcionResponse;
import com.tecnicoya.api.exception.AccesoDenegadoException;
import com.tecnicoya.api.exception.ConflictoException;
import com.tecnicoya.api.exception.RecursoNoEncontradoException;
import com.tecnicoya.api.exception.ReglaNegocioException;
import com.tecnicoya.api.model.PlanSuscripcion;
import com.tecnicoya.api.model.Suscripcion;
import com.tecnicoya.api.model.Tecnico;
import com.tecnicoya.api.model.Usuario;
import com.tecnicoya.api.model.enums.EstadoRegistro;
import com.tecnicoya.api.model.enums.EstadoSuscripcion;
import com.tecnicoya.api.security.ControlAcceso;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.time.LocalDate;
import java.util.Optional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
@ExtendWith(MockitoExtension.class)
class SuscripcionServiceImplTest {
 private static final LocalDate INICIO = LocalDate.of(2026, 1, 1);
 private static final LocalDate FIN = LocalDate.of(2026, 12, 31);
 @Mock
 private ISuscripcionDao suscripcionDao;
 @Mock
 private ITecnicoDao tecnicoDao;
 @Mock
 private IPlanSuscripcionDao planSuscripcionDao;
@Mock
 private ControlAcceso controlAcceso;
 @InjectMocks
 private SuscripcionServiceImpl suscripcionService;
 @Test
 void crear_sinEstado_quedaPendienteYSinFechaDeCancelacion() {
 when(tecnicoDao.buscarPorId(1L)).thenReturn(Optional.of(tecnico(1L, 10L)));
 when(planSuscripcionDao.buscarPorId(5L)).thenReturn(Optional.of(plan(5L, EstadoRegistro.ACTIVO)));
 when(suscripcionDao.guardar(any(Suscripcion.class))).thenAnswer(inv -> inv.getArgument(0));
 SuscripcionResponse respuesta = suscripcionService.crear(request(INICIO, FIN, null, null));
 assertThat(respuesta.estadoSuscripcion()).isEqualTo(EstadoSuscripcion.PENDIENTE);
 assertThat(respuesta.fechaCancelacion()).isNull();
 assertThat(respuesta.nombrePlan()).isEqualTo("Plan Pro");
 verify(controlAcceso, never()).exigirAdministrador(anyString());
 }
 @Test
 void crear_tecnicoInexistente_lanzaRecursoNoEncontrado() {
 when(tecnicoDao.buscarPorId(1L)).thenReturn(Optional.empty());
 assertThatThrownBy(() -> suscripcionService.crear(request(INICIO, FIN, null, null)))
 .isInstanceOf(RecursoNoEncontradoException.class);
 verify(suscripcionDao, never()).guardar(any());
 }
 @Test
 void crear_planInactivo_lanzaReglaNegocio() {
 when(tecnicoDao.buscarPorId(1L)).thenReturn(Optional.of(tecnico(1L, 10L)));
 when(planSuscripcionDao.buscarPorId(5L)).thenReturn(Optional.of(plan(5L, EstadoRegistro.INACTIVO)));
 assertThatThrownBy(() -> suscripcionService.crear(request(INICIO, FIN, null, null)))
 .isInstanceOf(ReglaNegocioException.class)
 .hasMessageContaining("no está ACTIVO");
 verify(suscripcionDao, never()).guardar(any());
 }
 @Test
 void crear_fechaFinIgualAFechaInicio_lanzaReglaNegocio() {
 when(tecnicoDao.buscarPorId(1L)).thenReturn(Optional.of(tecnico(1L, 10L)));
 when(planSuscripcionDao.buscarPorId(5L)).thenReturn(Optional.of(plan(5L, EstadoRegistro.ACTIVO)));
 assertThatThrownBy(() -> suscripcionService.crear(request(INICIO, INICIO, null, null)))
 .isInstanceOf(ReglaNegocioException.class)
 .hasMessageContaining("posterior");
 verify(suscripcionDao, never()).guardar(any());
 }
 @Test
 void crear_fechaDeCancelacionSinEstadoCancelada_lanzaReglaNegocio() {
 when(tecnicoDao.buscarPorId(1L)).thenReturn(Optional.of(tecnico(1L, 10L)));
 when(planSuscripcionDao.buscarPorId(5L)).thenReturn(Optional.of(plan(5L, EstadoRegistro.ACTIVO)));
 assertThatThrownBy(() -> suscripcionService.crear(request(INICIO, FIN, INICIO.plusDays(10), null)))
 .isInstanceOf(ReglaNegocioException.class)
 .hasMessageContaining("solo aplica");
 verify(suscripcionDao, never()).guardar(any());
 }
 @Test
 void crear_estadoNoPendienteSinSerAdministrador_seDeniega() {
 when(tecnicoDao.buscarPorId(1L)).thenReturn(Optional.of(tecnico(1L, 10L)));
 doThrow(new AccesoDenegadoException("No tiene permiso"))
 .when(controlAcceso).exigirAdministrador(anyString());
 assertThatThrownBy(() -> suscripcionService.crear(request(INICIO, FIN, null, EstadoSuscripcion.ACTIVA)))
 .isInstanceOf(AccesoDenegadoException.class);
 verify(suscripcionDao, never()).guardar(any());
 }
 @Test
 void crear_activaCuandoYaHayOtraActiva_lanzaConflicto() {
 when(tecnicoDao.buscarPorId(1L)).thenReturn(Optional.of(tecnico(1L, 10L)));
 when(planSuscripcionDao.buscarPorId(5L)).thenReturn(Optional.of(plan(5L, EstadoRegistro.ACTIVO)));
 when(suscripcionDao.existePorTecnicoYEstado(1L, EstadoSuscripcion.ACTIVA)).thenReturn(true);
 assertThatThrownBy(() -> suscripcionService.crear(request(INICIO, FIN, null, EstadoSuscripcion.ACTIVA)))
 .isInstanceOf(ConflictoException.class)
 .hasMessageContaining("ya tiene una suscripción ACTIVA");
 verify(suscripcionDao, never()).guardar(any());
 }
 @Test
 void crear_canceladaSinFechaDeCancelacion_usaLaFechaDeHoy() {
 when(tecnicoDao.buscarPorId(1L)).thenReturn(Optional.of(tecnico(1L, 10L)));
 when(planSuscripcionDao.buscarPorId(5L)).thenReturn(Optional.of(plan(5L, EstadoRegistro.ACTIVO)));
 when(suscripcionDao.guardar(any(Suscripcion.class))).thenAnswer(inv -> inv.getArgument(0));
 SuscripcionResponse respuesta = suscripcionService.crear(request(INICIO, FIN, null, EstadoSuscripcion.CANCELADA));
 assertThat(respuesta.estadoSuscripcion()).isEqualTo(EstadoSuscripcion.CANCELADA);
 assertThat(respuesta.fechaCancelacion()).isNotNull();
 }
 @Test
 void obtenerPorId_inexistente_lanzaRecursoNoEncontrado() {
 when(suscripcionDao.buscarPorId(99L)).thenReturn(Optional.empty());
 assertThatThrownBy(() -> suscripcionService.obtenerPorId(99L))
 .isInstanceOf(RecursoNoEncontradoException.class);
 }
 @Test
 void actualizar_sinCambiarCondiciones_noExigeAdministrador() {
 Suscripcion existente = suscripcion(1L, EstadoSuscripcion.PENDIENTE);
 when(suscripcionDao.buscarPorId(1L)).thenReturn(Optional.of(existente));
 when(suscripcionDao.guardar(any(Suscripcion.class))).thenAnswer(inv -> inv.getArgument(0));
 SuscripcionResponse respuesta = suscripcionService.actualizar(1L, request(INICIO, FIN, null, null));
 assertThat(respuesta.estadoSuscripcion()).isEqualTo(EstadoSuscripcion.PENDIENTE);
 verify(controlAcceso, never()).exigirAdministrador(anyString());
 }
 @Test
 void actualizar_cambioDeFechasSinSerAdministrador_seDeniega() {
 Suscripcion existente = suscripcion(1L, EstadoSuscripcion.PENDIENTE);
 when(suscripcionDao.buscarPorId(1L)).thenReturn(Optional.of(existente));
 doThrow(new AccesoDenegadoException("No tiene permiso"))
 .when(controlAcceso).exigirAdministrador(anyString());
 assertThatThrownBy(() -> suscripcionService.actualizar(1L, request(INICIO, FIN.plusDays(30), null, null)))
 .isInstanceOf(AccesoDenegadoException.class);
 verify(suscripcionDao, never()).guardar(any());
 }
 @Test
 void eliminar_suscripcionExistente_laBorraDelDao() {
 Suscripcion existente = suscripcion(1L, EstadoSuscripcion.PENDIENTE);
 when(suscripcionDao.buscarPorId(1L)).thenReturn(Optional.of(existente));
 suscripcionService.eliminar(1L);
 verify(suscripcionDao).eliminar(existente);
 }
 @Test
 void eliminar_suscripcionInexistente_lanzaRecursoNoEncontrado() {
 when(suscripcionDao.buscarPorId(99L)).thenReturn(Optional.empty());
 assertThatThrownBy(() -> suscripcionService.eliminar(99L))
 .isInstanceOf(RecursoNoEncontradoException.class);
 verify(suscripcionDao, never()).eliminar(any());
 }
 private static SuscripcionRequest request(LocalDate inicio, LocalDate fin, LocalDate cancelacion,
 EstadoSuscripcion estado) {
 return new SuscripcionRequest(1L, 5L, inicio, fin, cancelacion, estado);
 }
 private static Tecnico tecnico(Long idTecnico, Long idUsuario) {
 Usuario usuario = new Usuario();
 usuario.setIdUsuario(idUsuario);
 usuario.setNombres("Carlos");
 usuario.setApellidos("Ramos");
 Tecnico tecnico = new Tecnico();
 tecnico.setIdTecnico(idTecnico);
 tecnico.setUsuario(usuario);
 return tecnico;
 }
 private static PlanSuscripcion plan(Long idPlan, EstadoRegistro estado) {
 PlanSuscripcion plan = new PlanSuscripcion();
 plan.setIdPlan(idPlan);
 plan.setNombrePlan("Plan Pro");
 plan.setEstado(estado);
 return plan;
 }
 private static Suscripcion suscripcion(Long id, EstadoSuscripcion estado) {
 Suscripcion suscripcion = new Suscripcion();
 suscripcion.setIdSuscripcion(id);
 suscripcion.setTecnico(tecnico(1L, 10L));
 suscripcion.setPlan(plan(5L, EstadoRegistro.ACTIVO));
 suscripcion.setFechaInicio(INICIO);
 suscripcion.setFechaFin(FIN);
 suscripcion.setEstadoSuscripcion(estado);
 return suscripcion;
 }
}