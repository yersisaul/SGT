# Documentación del modelo de datos

| Alcance | Entidad-Relación | Modelo físico | Script SQL |
|---|---|---|---|
| Sitio web: usuarios, productos y servicios | `modelo_entidad_relacion_productos_servicios.png/.svg` | `modelo_fisico_productos_servicios.png/.svg` | `modelo_logico_productos_servicios.sql` |
| Sistema de Gestión de Tickets (tablas principales) | `modelo_entidad_relacion_gestion_tickets.png/.svg` | `modelo_fisico_gestion_tickets.png/.svg` | `modelo_logico_gestion_tickets.sql` |

Fuente: entidades JPA de `cfbd.co.sgt.model` (actualizado 2026-11-16).

## Diferencia con el código

Por requerimiento académico, `web_producto` incluye las columnas `precio`
(`NUMERIC(12,2)`) y `stock` (`INTEGER`) **solo en esta documentación**. No existen
en la entidad `WebProducto` ni en la base de datos desplegada.

## Regenerar los diagramas

Los SVG se generan con Python (sin dependencias) y los PNG con Edge en modo headless:

```bash
cd documentacion/generador
python web.py ..
python tickets.py ..
bash render.sh ..
```
