import { Component, ElementRef, HostListener, computed, inject, input, model, signal } from '@angular/core';

import { LucideCheck, LucideChevronDown } from '../../icons/lucide-icons';
import { SelectOption } from '../select/select';

let nextMultiSelectId = 0;

/**
 * Selector múltiple compacto para barras de filtro: un botón con la etiqueta
 * (y cuántos valores hay elegidos) que despliega una lista de casillas. Vacío
 * = sin filtro. Con muchas opciones (p. ej. activos o ejecutores) muestra un
 * buscador interno para no recorrer la lista entera.
 */
@Component({
  selector: 'app-multi-select',
  imports: [LucideChevronDown, LucideCheck],
  templateUrl: './multi-select.html',
  styleUrl: './multi-select.css',
})
export class MultiSelect {
  private readonly host = inject(ElementRef<HTMLElement>);

  readonly label = input.required<string>();
  readonly options = input<SelectOption[]>([]);
  readonly value = model<string[]>([]);

  protected readonly panelId = `app-multi-select-${nextMultiSelectId++}`;
  protected readonly abierto = signal(false);
  protected readonly busqueda = signal('');

  private static readonly UMBRAL_BUSQUEDA = 8;
  protected readonly conBusqueda = computed(() => this.options().length > MultiSelect.UMBRAL_BUSQUEDA);

  private readonly seleccion = computed(() => new Set(this.value()));

  protected readonly visibles = computed(() => {
    const term = this.busqueda().trim().toLowerCase();
    return term ? this.options().filter((o) => o.label.toLowerCase().includes(term)) : this.options();
  });

  /** "Estado", "Estado: Pendiente" o "Estado · 3". */
  protected readonly resumen = computed(() => {
    const elegidos = this.value();
    if (elegidos.length === 0) return this.label();
    if (elegidos.length === 1) {
      const opcion = this.options().find((o) => o.value === elegidos[0]);
      return `${this.label()}: ${opcion?.label ?? '1'}`;
    }
    return `${this.label()} · ${elegidos.length}`;
  });

  protected estaElegido(valor: string): boolean {
    return this.seleccion().has(valor);
  }

  protected alternar(): void {
    this.abierto.update((v) => !v);
    if (!this.abierto()) this.busqueda.set('');
  }

  protected toggle(valor: string): void {
    const actual = this.value();
    this.value.set(actual.includes(valor) ? actual.filter((v) => v !== valor) : [...actual, valor]);
  }

  protected limpiar(): void {
    this.value.set([]);
  }

  private cerrar(): void {
    this.abierto.set(false);
    this.busqueda.set('');
  }

  @HostListener('document:click', ['$event'])
  protected onDocumentClick(event: MouseEvent): void {
    if (this.abierto() && !this.host.nativeElement.contains(event.target as Node)) {
      this.cerrar();
    }
  }

  @HostListener('keydown.escape', ['$event'])
  protected onEscape(event: Event): void {
    if (this.abierto()) {
      // Que el Escape cierre solo el desplegable y no un diálogo de fondo.
      event.stopPropagation();
      this.cerrar();
    }
  }
}
