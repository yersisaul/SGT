import { Component, input, model, output } from '@angular/core';

import { LucideSearch, LucideX } from '../../icons/lucide-icons';

/**
 * Barra de filtros común a Kanban y Tabla: texto libre + los selectores que
 * proyecte la vista (app-multi-select). El filtrado lo resuelve la vista
 * contenedora, así ambos modos muestran exactamente el mismo subconjunto.
 */
@Component({
  selector: 'app-filtros-bar',
  imports: [LucideSearch, LucideX],
  templateUrl: './filtros-bar.html',
  styleUrl: './filtros-bar.css',
})
export class FiltrosBar {
  readonly placeholder = input('Buscar…');
  readonly ariaLabel = input('Buscar');
  readonly busqueda = model('');
  /** Hay algún filtro aplicado (texto o selector): muestra "Limpiar filtros". */
  readonly hayFiltros = input(false);
  readonly total = input(0);
  readonly visibles = input(0);

  readonly limpiar = output<void>();
}
