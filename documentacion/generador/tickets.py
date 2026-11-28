"""Modelos E-R y físico: núcleo del Sistema de Gestión de Tickets."""
import sys
from diag import *

OUT = sys.argv[1]
V = "varchar(255)"
T = "timestamptz"

# ------------------------------------------------------------ físico
s = Svg(2410, 1210)
s.title("SGT · Modelo Físico (PostgreSQL) — Gestión de Tickets",
        "Tablas principales del flujo Solicitud → Requerimiento → Aprobación → Orden de Trabajo")
X = [40, 520, 1000, 1480, 1960]
W = 410
rol = Table(s, X[0], 100, W, "rol", [("PK", "id_rol", "uuid"), ("", "nombre", V), ("", "descripcion", V)])
usu = Table(s, X[1], 100, W, "usuario", [
    ("PK", "id_usuario", "uuid"), ("FK", "id_rol", "uuid NN", "rol"), ("", "email", V),
    ("", "password_hash", V), ("", "nombres", V), ("", "apellidos", V), ("", "url_img", V),
    ("", "habilitado", "boolean NN DF true"), ("", "eliminado_en", T)])
ue = Table(s, X[2], 100, W, "usuario_especialidad", [
    ("PK", "id_usuario_especialidad", "uuid"), ("FK UK", "id_usuario", "uuid NN", "usuario"),
    ("FK UK", "id_especialidad", "uuid NN", "especialidad"), ("", "es_responsable", "boolean NN")])
esp = Table(s, X[3], 100, W, "especialidad", [("PK", "id_especialidad", "uuid"), ("", "nombre", V),
                                               ("", "descripcion", V)], PURPLE)
est = Table(s, X[4], 100, W, "estado", [("PK", "id_estado", "uuid"), ("", "nombre", V)], PURPLE)

act = Table(s, X[0], 420, W, "activo", [
    ("PK", "id_activo", "uuid"), ("FK", "id_especialidad", "uuid NN", "especialidad"), ("", "codigo", V),
    ("", "nombre", V), ("", "descripcion", V), ("", "ubicacion", V), ("", "url_img", V)], PURPLE)
sol = Table(s, X[1], 420, W, "solicitud", [
    ("PK", "id_solicitud", "uuid"), ("FK", "id_usuario", "uuid NN", "usuario"),
    ("FK", "id_activo", "uuid NN", "activo"), ("FK", "id_estado", "uuid NN", "estado"),
    ("FK", "id_especialidad", "uuid NN", "especialidad"), ("", "numero_solicitud", V),
    ("", "prioridad", V), ("", "fecha_registro", T), ("", "descripcion", "text"),
    ("", "url_adjunto", V), ("", "eliminado_en", T), ("FK", "id_usuario_eliminado", "uuid", "usuario")], TEAL)
req = Table(s, X[2], 420, W, "requerimiento", [
    ("PK", "id_requerimiento", "uuid"), ("FK", "id_usuario", "uuid NN", "usuario"),
    ("FK", "id_estado", "uuid NN", "estado"), ("FK", "id_especialidad", "uuid NN", "especialidad"),
    ("FK", "id_solicitud", "uuid", "solicitud"), ("", "numero_requerimiento", V),
    ("", "fecha_registro", T), ("", "descripcion", "text"), ("", "url_adjunto", V),
    ("", "fecha_aviso_sla", T), ("", "eliminado_en", T),
    ("FK", "id_usuario_eliminado", "uuid", "usuario")], TEAL)
apr = Table(s, X[3], 420, W, "aprobacion", [
    ("PK", "id_aprobacion", "uuid"), ("FK", "id_requerimiento", "uuid NN", "requerimiento"),
    ("FK", "id_usuario", "uuid NN", "usuario"), ("", "aprobado", "boolean"), ("", "comentario", "text"),
    ("", "fecha_aprobacion", T), ("", "url_adjunto", V)], TEAL)

ord_ = Table(s, X[2], 800, W, "orden", [
    ("PK", "id_orden", "uuid"), ("FK", "id_usuario", "uuid", "usuario"),
    ("FK", "id_estado", "uuid NN", "estado"), ("FK", "id_especialidad", "uuid NN", "especialidad"),
    ("FK", "id_solicitud", "uuid", "solicitud"), ("FK", "id_requerimiento", "uuid", "requerimiento"),
    ("", "numero_orden", V), ("", "fecha_registro", T), ("", "fecha_cierre", T),
    ("", "url_adjunto", V), ("", "eliminado_en", T), ("FK", "id_usuario_eliminado", "uuid", "usuario")], TEAL)
asg = Table(s, X[3], 800, W, "asignacion_orden", [
    ("PK", "id_asignacion_orden", "uuid"), ("FK", "id_orden", "uuid NN", "orden"),
    ("", "tipo", "varchar(30) NN"), ("FK", "id_especialidad_origen", "uuid", "especialidad"),
    ("FK", "id_especialidad_destino", "uuid NN", "especialidad"),
    ("FK", "id_usuario_origen", "uuid", "usuario"), ("FK", "id_usuario_destino", "uuid", "usuario"),
    ("FK", "id_usuario_actor", "uuid NN", "usuario"), ("", "motivo", "text"), ("", "fecha", T + " NN")], TEAL)
his = Table(s, X[4], 800, W, "historial_orden", [
    ("PK", "id_historial_orden", "uuid"), ("FK", "id_orden", "uuid NN", "orden"),
    ("FK", "id_usuario", "uuid NN", "usuario"), ("FK", "id_estado_anterior", "uuid NN", "estado"),
    ("FK", "id_estado_nuevo", "uuid NN", "estado"), ("", "fecha", T), ("", "comentario", "text")], TEAL)


def side(a, ca, b, cb, k1, k2, gx):
    """a (derecha) → b (izquierda) o viceversa, por el canal vertical gx."""
    ya, yb = a.ry(ca), b.ry(cb)
    ax = a.r if a.x < b.x else a.x
    bx = b.x if a.x < b.x else b.r
    rel(s, [(ax, ya), (gx, ya), (gx, yb), (bx, yb)], k1, k2)


side(rol, "id_rol", usu, "id_rol", "one", "zero_many", 485)
side(usu, "id_usuario", ue, "id_usuario", "one", "zero_many", 965)
side(esp, "id_especialidad", ue, "id_especialidad", "one", "zero_many", 1445)
hx = usu.cx + 60  # cruce con usuario→solicitud: se dibuja un salto
s.line([(esp.cx, esp.b), (esp.cx, 380), (hx + 8, 380)])
s.add(f'<path d="M{hx+8} 380 A8 8 0 0 0 {hx-8} 380" fill="none" stroke="{LINE}" stroke-width="1.6"/>')
s.line([(hx - 8, 380), (act.cx, 380), (act.cx, act.y)])
marker(s, esp.cx, esp.b, 0, 1, "one"); marker(s, act.cx, act.y, 0, -1, "zero_many")
side(act, "id_activo", sol, "id_activo", "one", "zero_many", 485)
rel(s, [(usu.cx + 60, usu.b), (usu.cx + 60, sol.y)], "one", "zero_many")
side(sol, "id_solicitud", req, "id_solicitud", "zero_one", "zero_many", 965)
side(req, "id_requerimiento", apr, "id_requerimiento", "one", "zero_many", 1445)
rel(s, [(req.cx, req.b), (req.cx, ord_.y)], "zero_one", "zero_many")
rel(s, [(sol.cx, sol.b), (sol.cx, ord_.ry("id_solicitud")), (ord_.x, ord_.ry("id_solicitud"))], "zero_one", "zero_many")
side(ord_, "id_orden", asg, "id_orden", "one", "zero_many", 1445)
rel(s, [(ord_.cx, ord_.b), (ord_.cx, 1150), (his.cx, 1150), (his.cx, his.b)], "one", "zero_many")

physical_legend(s, 40, 820, ["→ tabla = tabla a la que apunta la FK",
                             "tipo (asignacion_orden): ENCOLADA, TOMADA, ASIGNADA,",
                             "CONFIRMADA, DEVUELTA, REASIGNADA_ESPECIALIDAD"])
note(s, 40, 1030, 640, "Lectura del diagrama", [
    "Las FK hacia usuario, estado y especialidad desde las tablas de casos",
    "se indican con → tabla y no se dibujan, para no saturar el diagrama.",
    "_orden.id_usuario NULL = OT en la cola de su especialidad."])
s.save(f"{OUT}/modelo_fisico_gestion_tickets.svg")

# ------------------------------------------------------------ E-R
s = Svg(1780, 1270)
s.title("SGT · Modelo Entidad-Relación — Gestión de Tickets",
        "Entidades principales del flujo Solicitud → Requerimiento → Aprobación → Orden de Trabajo")
C = [60, 520, 980, 1440]
EW = 280
esp = Entity(s, C[0], 110, EW, "ESPECIALIDAD", ["id_especialidad", "nombre", "descripcion"], PURPLE)
usu = Entity(s, C[1], 110, EW, "USUARIO", ["id_usuario", "email", "password_hash", "nombres",
                                           "apellidos", "url_img", "habilitado", "eliminado_en"])
rol = Entity(s, C[2], 110, EW, "ROL", ["id_rol", "nombre", "descripcion"])
est = Entity(s, C[3], 110, EW, "ESTADO", ["id_estado", "nombre"], PURPLE)
act = Entity(s, C[0], 494, EW, "ACTIVO", ["id_activo", "codigo", "nombre", "descripcion",
                                          "ubicacion", "url_img"], PURPLE)
sol = Entity(s, C[1], 494, EW, "SOLICITUD", ["id_solicitud", "numero_solicitud", "prioridad",
                                             "fecha_registro", "descripcion", "url_adjunto", "eliminado_en"], TEAL)
req = Entity(s, C[2], 494, EW, "REQUERIMIENTO", ["id_requerimiento", "numero_requerimiento",
                                                 "fecha_registro", "descripcion", "url_adjunto",
                                                 "fecha_aviso_sla", "eliminado_en"], TEAL)
apr = Entity(s, C[3], 494, EW, "APROBACION", ["id_aprobacion", "aprobado", "comentario",
                                              "fecha_aprobacion", "url_adjunto"], TEAL)
ordn = Entity(s, 750, 864, EW, "ORDEN DE TRABAJO", ["id_orden", "numero_orden", "fecha_registro",
                                                    "fecha_cierre", "url_adjunto", "eliminado_en"], TEAL)
his = Entity(s, C[0], 940, EW, "HISTORIAL_ORDEN", ["id_historial_orden", "fecha", "comentario"], TEAL)
asg = Entity(s, C[3], 930, EW, "ASIGNACION_ORDEN", ["id_asignacion_orden", "tipo", "motivo", "fecha"], TEAL)

# fila 1
s.line([(esp.r, 172), (usu.x, 172)]); diamond(s, 430, 172, "pertenece", 130, 56)
card(s, 356, 162, "M", "start"); card(s, 506, 162, "N", "end")
s.text(430, 222, "USUARIO_ESPECIALIDAD", 11, MUTED, italic=True, anchor="middle")
s.text(430, 238, "(es_responsable)", 11, MUTED, italic=True, anchor="middle")
s.line([(usu.r, 172), (rol.x, 172)]); diamond(s, 890, 172, "tiene", 120, 56)
card(s, 816, 162, "N", "start"); card(s, 966, 162, "1", "end")
s.line([(est.cx, est.b), (est.cx, 240)], dash="5 4")
note(s, est.x - 30, 240, EW + 60, "ESTADO (catálogo)", [
    "1:N con SOLICITUD, REQUERIMIENTO y",
    "ORDEN DE TRABAJO (estado actual).",
    "1:N con HISTORIAL_ORDEN",
    "(estado anterior y estado nuevo)."])

# verticales fila 1 → fila 2
s.line([(esp.cx, esp.b), (esp.cx, act.y)]); diamond(s, esp.cx, 364, "clasifica", 130, 56)
card(s, esp.cx + 14, esp.b + 22, "1", "start"); card(s, esp.cx + 14, act.y - 10, "N", "start")
s.line([(usu.cx, usu.b), (usu.cx, sol.y)]); diamond(s, usu.cx, 424, "registra", 120, 50)
card(s, usu.cx + 14, usu.b + 18, "1", "start"); card(s, usu.cx + 14, sol.y - 6, "N", "start")

# fila 2
s.line([(act.r, 574), (sol.x, 574)]); diamond(s, 430, 574, "reporta", 120, 56)
card(s, 356, 564, "1", "start"); card(s, 506, 564, "N", "end")
s.line([(sol.r, 574), (req.x, 574)]); diamond(s, 890, 574, "origina", 120, 56)
card(s, 816, 564, "0..1", "start"); card(s, 966, 564, "0..N", "end")
s.line([(req.r, 574), (apr.x, 574)]); diamond(s, 1350, 574, "recibe", 120, 56)
card(s, 1276, 564, "1", "start"); card(s, 1426, 564, "0..N", "end")

# fila 2 → orden
s.line([(sol.cx, sol.b), (sol.cx, 900), (ordn.x, 900)]); diamond(s, sol.cx, 790, "genera", 120, 56)
card(s, sol.cx + 14, sol.b + 22, "0..1", "start"); card(s, ordn.x - 8, 890, "0..N", "end")
s.line([(req.cx, req.b), (req.cx, 900), (ordn.r, 900)]); diamond(s, req.cx, 790, "genera", 120, 56)
card(s, req.cx + 14, req.b + 22, "0..1", "start"); card(s, ordn.r + 8, 890, "0..N", "start")

# fila 3
s.line([(his.r, 1000), (ordn.x, 1000)]); diamond(s, 545, 1000, "registra", 130, 56)
card(s, 356, 990, "N", "start"); card(s, 736, 990, "1", "end")
s.line([(ordn.r, 1000), (asg.x, 1000)]); diamond(s, 1235, 1000, "asigna", 120, 56)
card(s, 1046, 990, "1", "start"); card(s, 1426, 990, "N", "end")

note(s, 60, 1110, 860, "Relaciones con catálogos y usuarios (no dibujadas)", [
    "ESPECIALIDAD 1:N SOLICITUD, REQUERIMIENTO, ORDEN (cola de la especialidad) y ASIGNACION_ORDEN (origen/destino).",
    "USUARIO 1:N REQUERIMIENTO (despachador), APROBACION (administrador), ASIGNACION_ORDEN e HISTORIAL_ORDEN.",
    "USUARIO 0..1:N ORDEN: responsable de ejecutarla; sin usuario la OT está en la cola de su especialidad.",
    "_Una ORDEN se origina en una SOLICITUD (bajo contrato) o en un REQUERIMIENTO aprobado."])
er_legend(s, 1000, 1124, [(NAVY, "Seguridad"), (PURPLE, "Catálogos"), (TEAL, "Gestión de casos")])
s.save(f"{OUT}/modelo_entidad_relacion_gestion_tickets.svg")
