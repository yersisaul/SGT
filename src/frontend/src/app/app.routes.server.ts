import { RenderMode, ServerRoute } from '@angular/ssr';

export const serverRoutes: ServerRoute[] = [
  {
    // El área autenticada depende de localStorage/JWT (no existen en build time)
    // y de authGuard, que siempre redirigiría a /login durante el prerender.
    path: 'app/**',
    renderMode: RenderMode.Client
  },
  {
    // Login del panel del sitio web: sin guard, se prerenderiza como "/".
    path: 'web/login',
    renderMode: RenderMode.Prerender
  },
  {
    // Panel del sitio web: mismo caso que app/** (webGuard). Prerenderizado,
    // cada sección quedaba como un meta refresh al login y un F5 la perdía.
    path: 'web/**',
    renderMode: RenderMode.Client
  },
  {
    path: '**',
    renderMode: RenderMode.Prerender
  }
];
