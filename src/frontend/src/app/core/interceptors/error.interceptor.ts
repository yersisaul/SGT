import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';

import { AuthService } from '../auth/auth.service';
import { NotificationService } from '../../shared/services/notification.service';
import { extractApiErrorMessage } from '../../shared/utils/api-error.util';

export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);
  const notifications = inject(NotificationService);

  return next(req).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse) {
        // Login y registro muestran sus errores dentro del formulario (p. ej.
        // 403 de cuenta a la espera de aprobación), nunca como toast.
        const isLoginRequest = req.url.includes('/auth/login') || req.url.includes('/auth/registro');
        // El cambio de contraseña también muestra sus errores en el diálogo,
        // pero un 401 ahí sí es sesión vencida.
        const enFormulario = isLoginRequest || req.url.includes('/auth/password');

        if (error.status === 401 && !isLoginRequest) {
          authService.logout();
          notifications.error('Tu sesión expiró. Inicia sesión nuevamente.');
        } else if (error.status === 403 && !enFormulario) {
          notifications.error('No tienes permiso para realizar esta operación.');
        } else if (error.status === 429) {
          notifications.error(extractApiErrorMessage(error) || 'Demasiadas solicitudes, intenta más tarde.');
        } else if (error.status === 0) {
          notifications.error('No se pudo conectar con el servidor.');
        } else if (!enFormulario) {
          // Los errores del login se muestran inline en el propio formulario,
          // no como toast, para no duplicar el mensaje. Los 409 de reglas de
          // negocio (p.ej. generar-orden) caen acá con su mensaje real.
          notifications.error(extractApiErrorMessage(error));
        }
      }
      return throwError(() => error);
    }),
  );
};
