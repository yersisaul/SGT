import { DatePipe } from '@angular/common';
import { Component, computed, effect, input, output, signal } from '@angular/core';
import { LucideArrowUpDown, LucideChevronLeft, LucideChevronRight, LucideTrash } from '../../../../../shared/icons/lucide-icons';

import { Badge } from '../../../../../shared/components/badge/badge';
import { Button } from '../../../../../shared/components/button/button';
import { estadoBadgeVariant } from '../../../../../shared/utils/estado-badge.util';
import { prioridadBadgeVariant } from '../../../../../shared/utils/prioridad-badge.util';
import { SolicitudView } from '../../solicitud-view.model';

type SortKey = 'numero' | 'prioridad' | 'fecha';

const PAGE_SIZE = 10;

/**
 * Vista de tabla sobre la misma lista que consume el Kanban (GET
 * /api/solicitudes no pagina ni filtra server-side). Los filtros viven en la
 * vista contenedora (comunes a Kanban y Tabla): aquí llegan ya filtrados y
 * solo se ordenan y paginan.
 */
@Component({
  selector: 'app-solicitud-tabla',
  imports: [DatePipe, Badge, Button, LucideArrowUpDown, LucideChevronLeft, LucideChevronRight, LucideTrash],
  templateUrl: './tabla.html',
  styleUrl: './tabla.css',
})
export class Tabla {
  readonly items = input.required<SolicitudView[]>();
  readonly canDelete = input(false);

  readonly open = output<SolicitudView>();
  readonly delete = output<SolicitudView>();

  protected readonly estadoBadgeVariant = estadoBadgeVariant;
  protected readonly prioridadBadgeVariant = prioridadBadgeVariant;

  protected readonly sortKey = signal<SortKey>('fecha');
  protected readonly sortAsc = signal(false);
  protected readonly page = signal(1);
  protected readonly pageSize = PAGE_SIZE;

  // Al cambiar los filtros se vuelve a la primera página. Se observa solo la
  // cantidad (computed memoizado) para que editar una fila no saque al
  // usuario de la página en la que estaba.
  private readonly cantidad = computed(() => this.items().length);

  constructor() {
    effect(() => {
      this.cantidad();
      this.page.set(1);
    });
  }

  protected readonly ordenados = computed(() => {
    const key = this.sortKey();
    const asc = this.sortAsc();
    const copia = [...this.items()];
    copia.sort((a, b) => {
      let comparison = 0;
      if (key === 'numero') {
        comparison = a.raw.numeroSolicitud.localeCompare(b.raw.numeroSolicitud);
      } else if (key === 'prioridad') {
        comparison = a.raw.prioridad.localeCompare(b.raw.prioridad);
      } else {
        comparison = a.raw.fecha_registro.localeCompare(b.raw.fecha_registro);
      }
      return asc ? comparison : -comparison;
    });
    return copia;
  });

  protected readonly totalPaginas = computed(() => Math.max(1, Math.ceil(this.ordenados().length / this.pageSize)));

  protected readonly paginados = computed(() => {
    const paginaActual = Math.min(this.page(), this.totalPaginas());
    const start = (paginaActual - 1) * this.pageSize;
    return this.ordenados().slice(start, start + this.pageSize);
  });

  protected toggleSort(key: SortKey): void {
    if (this.sortKey() === key) {
      this.sortAsc.set(!this.sortAsc());
    } else {
      this.sortKey.set(key);
      this.sortAsc.set(true);
    }
  }

  protected nextPage(): void {
    this.page.set(Math.min(this.page() + 1, this.totalPaginas()));
  }

  protected prevPage(): void {
    this.page.set(Math.max(this.page() - 1, 1));
  }
}
