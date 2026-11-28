"""Modelos E-R y físico: Productos y Servicios del sitio web."""
import sys
from diag import *

OUT = sys.argv[1]

# ------------------------------------------------------------ físico
s = Svg(1500, 1010)
s.title("SGT · Modelo Físico (PostgreSQL)",
        "Tablas web_producto y web_servicio con usuario, rol, permiso y rol_permiso")
V = "varchar(255)"
rol = Table(s, 60, 100, 380, "rol", [("PK", "id_rol", "uuid"), ("", "nombre", V), ("", "descripcion", V)])
rp = Table(s, 560, 100, 380, "rol_permiso", [("PK", "id_rol_permiso", "uuid"),
                                              ("FK", "id_rol", "uuid NN"), ("FK", "id_permiso", "uuid NN")])
per = Table(s, 1060, 100, 380, "permiso", [("PK", "id_permiso", "uuid"), ("", "codigo", V), ("", "descripcion", V)])
usu = Table(s, 60, 330, 380, "usuario", [
    ("PK", "id_usuario", "uuid"), ("FK", "id_rol", "uuid NN"), ("", "email", V),
    ("", "password_hash", V), ("", "nombres", V), ("", "apellidos", V), ("", "url_img", V),
    ("", "habilitado", "boolean NN DF true"), ("", "eliminado_en", "timestamptz")])
prod = Table(s, 560, 330, 380, "web_producto", [
    ("PK", "id_producto", "uuid"), ("UK", "slug", "varchar(120) NN"), ("", "nombre", "varchar(150) NN"),
    ("", "subtitulo", "varchar(200)"), ("", "descripcion_corta", "varchar(300)"), ("", "descripcion", "text"),
    ("", "precio", "numeric(12,2) NN DF 0"), ("", "stock", "integer NN DF 0"),
    ("", "url_img", V), ("", "url_video", "varchar(500)"), ("", "caracteristicas", "jsonb"),
    ("", "modulos", "jsonb"), ("", "destacado", "boolean NN"), ("", "orden", "integer NN"),
    ("", "publicado", "boolean NN"), ("", "fecha_creacion", "timestamptz NN"),
    ("", "fecha_actualizacion", "timestamptz NN"), ("FK", "id_usuario_actualiza", "uuid")], TEAL)
serv = Table(s, 1060, 330, 380, "web_servicio", [
    ("PK", "id_servicio", "uuid"), ("UK", "slug", "varchar(120) NN"), ("", "nombre", "varchar(150) NN"),
    ("", "descripcion_corta", "varchar(300)"), ("", "descripcion", "text"), ("", "icono", "varchar(60)"),
    ("", "url_img", V), ("", "caracteristicas", "jsonb"), ("", "orden", "integer NN"),
    ("", "publicado", "boolean NN"), ("", "fecha_creacion", "timestamptz NN"),
    ("", "fecha_actualizacion", "timestamptz NN"), ("FK", "id_usuario_actualiza", "uuid")], TEAL)

rel(s, [(rol.r, rol.ry("id_rol")), (500, rol.ry("id_rol")), (500, rp.ry("id_rol")), (rp.x, rp.ry("id_rol"))], "one", "zero_many")
rel(s, [(per.x, per.ry("id_permiso")), (1000, per.ry("id_permiso")), (1000, rp.ry("id_permiso")), (rp.r, rp.ry("id_permiso"))], "one", "zero_many")
rel(s, [(rol.cx, rol.b), (rol.cx, usu.y)], "one", "zero_many")
y1 = prod.ry("id_usuario_actualiza")
rel(s, [(usu.r, usu.ry("id_usuario")), (500, usu.ry("id_usuario")), (500, y1), (prod.x, y1)], "zero_one", "zero_many")
y2 = serv.ry("id_usuario_actualiza")
rel(s, [(200, usu.b), (200, 820), (1000, 820), (1000, y2), (serv.x, y2)], "zero_one", "zero_many")
physical_legend(s, 60, 870, ["CHECK precio >= 0 · CHECK stock >= 0"])
s.save(f"{OUT}/modelo_fisico_productos_servicios.svg")

# ------------------------------------------------------------ E-R
s = Svg(1560, 1370)
s.title("SGT · Modelo Entidad-Relación",
        "Productos y Servicios del sitio web y su relación con Usuarios, Roles y Permisos")
rol = Entity(s, 190, 120, 300, "ROL", ["id_rol", "nombre", "descripcion"])
per = Entity(s, 1070, 120, 300, "PERMISO", ["id_permiso", "codigo", "descripcion"])
usu = Entity(s, 190, 410, 300, "USUARIO", ["id_usuario", "email", "password_hash", "nombres",
                                            "apellidos", "url_img", "habilitado", "eliminado_en"])
prod = Entity(s, 150, 820, 380, "PRODUCTO (web_producto)", [
    "id_producto", "slug", "nombre", "subtitulo", "descripcion_corta", "descripcion", "precio",
    "stock", "url_img", "url_video", "caracteristicas [lista]",
    "modulos [lista: nombre, grupo, descripcion]", "destacado", "orden", "publicado",
    "fecha_creacion", "fecha_actualizacion"], TEAL)
serv = Entity(s, 1040, 820, 360, "SERVICIO (web_servicio)", [
    "id_servicio", "slug", "nombre", "descripcion_corta", "descripcion", "icono", "url_img",
    "caracteristicas [lista]", "orden", "publicado", "fecha_creacion", "fecha_actualizacion"], TEAL)

s.line([(rol.r, 172), (per.x, 172)]); diamond(s, 780, 172, "posee")
card(s, 510, 160, "N"); card(s, 1050, 160, "M")
s.text(780, 228, "se implementa con la tabla", 12, MUTED, italic=True, anchor="middle")
s.text(780, 246, "asociativa ROL_PERMISO", 12, MUTED, italic=True, anchor="middle")

s.line([(340, rol.b), (340, usu.y)]); diamond(s, 340, 327, "pertenece", 150, 60)
card(s, 358, 268, "1"); card(s, 358, 400, "N")

s.line([(340, usu.b), (340, prod.y)]); diamond(s, 340, 737, "actualiza", 150, 60)
card(s, 368, 678, "0..1"); card(s, 368, 810, "0..N")

s.line([(usu.r, 530), (1220, 530), (1220, serv.y)]); diamond(s, 1220, 640, "actualiza", 150, 60)
card(s, 520, 518, "0..1"); card(s, 1250, 810, "0..N")

s.line([(1220, per.b), (1220, 330)], dash="5 4")
note(s, 980, 330, 480, "Autorización (regla de negocio, no es FK)", [
    "Los permisos web_catalogo.read / .create / .update / .delete",
    "habilitan la gestión de PRODUCTO y SERVICIO en el panel",
    "administrativo.", "_Sin sesión: solo lectura de lo publicado."])
er_legend(s, 600, 1190, [(NAVY, "Seguridad"), (TEAL, "Sitio web (CMS)")])
s.save(f"{OUT}/modelo_entidad_relacion_productos_servicios.svg")
