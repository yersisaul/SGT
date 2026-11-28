/** Minúsculas y sin tildes: "Implementación" coincide con "implementacion". */
export function normalizarBusqueda(texto: string | null | undefined): string {
  return (texto ?? '')
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .toLowerCase()
    .trim();
}

/** true si el término (ya normalizado) aparece en alguno de los campos. */
export function coincideTexto(termino: string, ...campos: (string | null | undefined)[]): boolean {
  return !termino || campos.some((campo) => normalizarBusqueda(campo).includes(termino));
}
