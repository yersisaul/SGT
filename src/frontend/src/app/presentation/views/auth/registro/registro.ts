import { Component, DestroyRef, afterNextRender, computed, inject, signal } from '@angular/core';
import { AbstractControl, FormControl, FormGroup, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { RegistroService } from '../../../../core/auth/registro.service';
import { APP_VERSION } from '../../../../core/config/app-version';
import { RegistroUsuarioResponse } from '../../../../core/models/auth.model';
import { BrandLogo } from '../../../../shared/components/brand-logo/brand-logo';
import { Button } from '../../../../shared/components/button/button';
import { Card } from '../../../../shared/components/card/card';
import { Input } from '../../../../shared/components/input/input';
import { LucideArrowLeft, LucideCircleCheck, LucideClock, LucideMail } from '../../../../shared/icons/lucide-icons';
import { extractApiErrorMessage } from '../../../../shared/utils/api-error.util';

type Paso = 'correo' | 'datos' | 'resultado';

/** Segundos antes de poder pedir otro código (evita reenvíos accidentales). */
const ESPERA_REENVIO = 30;

const passwordsIguales = (grupo: AbstractControl): ValidationErrors | null => {
  const password = grupo.get('password')?.value;
  const confirmar = grupo.get('confirmar')?.value;
  return password && confirmar && password !== confirmar ? { distintas: true } : null;
};

/**
 * Registro desde el login (mejora 2026-11-12):
 * 1) el usuario ingresa su correo y recibe un código de 6 dígitos (vence en
 *    5 minutos; el backend no lo guarda, solo devuelve un token firmado);
 * 2) ingresa el código y sus datos;
 * 3) correo de la organización → cuenta activa; externo → a la espera de
 *    aprobación de un administrador.
 */
@Component({
  selector: 'app-registro',
  imports: [ReactiveFormsModule, RouterLink, BrandLogo, Button, Card, Input, LucideArrowLeft, LucideCircleCheck, LucideClock, LucideMail],
  templateUrl: './registro.html',
  styleUrls: ['../login/login.css', './registro.css'],
})
export class Registro {
  private readonly registroService = inject(RegistroService);
  private readonly router = inject(Router);

  protected readonly version = APP_VERSION;
  protected readonly paso = signal<Paso>('correo');
  protected readonly enviando = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);
  protected readonly resultado = signal<RegistroUsuarioResponse | null>(null);

  private token: string | null = null;
  private vence = 0;
  private enviadoEn = 0;
  private readonly ahora = signal(Date.now());

  protected readonly restante = computed(() => Math.max(0, Math.ceil((this.vence - this.ahora()) / 1000)));
  protected readonly vencido = computed(() => this.paso() === 'datos' && this.restante() === 0);
  protected readonly reenvioEn = computed(() =>
    Math.max(0, ESPERA_REENVIO - Math.floor((this.ahora() - this.enviadoEn) / 1000)),
  );
  protected readonly restanteTexto = computed(() => {
    const s = this.restante();
    return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
  });

  protected readonly correoForm = new FormGroup({
    email: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.email, Validators.maxLength(255)] }),
  });

  protected readonly datosForm = new FormGroup(
    {
      codigo: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.pattern(/^\s*\d{6}\s*$/)] }),
      nombres: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(100)] }),
      apellidos: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(100)] }),
      password: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required, Validators.minLength(8), Validators.maxLength(72)],
      }),
      confirmar: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    },
    { validators: passwordsIguales },
  );

  constructor() {
    // Solo en el navegador: la ruta se prerenderiza y un intervalo en el
    // servidor impediría que el render termine.
    const destroyRef = inject(DestroyRef);
    afterNextRender(() => {
      const reloj = setInterval(() => this.ahora.set(Date.now()), 1000);
      destroyRef.onDestroy(() => clearInterval(reloj));
    });
  }

  protected get email(): string {
    return this.correoForm.controls.email.value.trim().toLowerCase();
  }

  protected enviarCodigo(): void {
    if (this.correoForm.invalid || this.enviando()) {
      this.correoForm.markAllAsTouched();
      return;
    }
    this.error.set(null);
    this.enviando.set(true);
    this.registroService.enviarCodigo({ email: this.email }).subscribe({
      next: (respuesta) => {
        this.token = respuesta.token_verificacion;
        this.enviadoEn = Date.now();
        this.vence = this.enviadoEn + respuesta.expira_en_segundos * 1000;
        this.ahora.set(Date.now());
        this.aviso.set(respuesta.mensaje);
        this.datosForm.controls.codigo.reset('');
        this.enviando.set(false);
        this.paso.set('datos');
      },
      error: (error: unknown) => {
        this.enviando.set(false);
        this.error.set(extractApiErrorMessage(error));
      },
    });
  }

  protected cambiarCorreo(): void {
    this.token = null;
    this.error.set(null);
    this.aviso.set(null);
    this.paso.set('correo');
  }

  protected registrar(): void {
    if (this.vencido()) {
      this.error.set('El código venció. Solicita uno nuevo.');
      return;
    }
    if (this.datosForm.invalid || this.enviando() || !this.token) {
      this.datosForm.markAllAsTouched();
      return;
    }
    this.error.set(null);
    this.enviando.set(true);
    const { codigo, nombres, apellidos, password } = this.datosForm.getRawValue();
    this.registroService
      .registrar({ token_verificacion: this.token, codigo: codigo.trim(), nombres: nombres.trim(), apellidos: apellidos.trim(), password })
      .subscribe({
        next: (respuesta) => {
          this.enviando.set(false);
          this.token = null;
          this.resultado.set(respuesta);
          this.paso.set('resultado');
        },
        error: (error: unknown) => {
          this.enviando.set(false);
          this.error.set(extractApiErrorMessage(error));
        },
      });
  }

  protected irAlLogin(): void {
    this.router.navigate(['/'], { queryParams: { email: this.resultado()?.email ?? this.email } });
  }

  protected errorDe(campo: 'codigo' | 'nombres' | 'apellidos' | 'password' | 'confirmar'): string | null {
    const control = this.datosForm.controls[campo];
    if (!control.touched) return null;
    if (campo === 'confirmar' && this.datosForm.hasError('distintas')) return 'Las contraseñas no coinciden';
    if (control.valid) return null;
    switch (campo) {
      case 'codigo':
        return 'Ingresa los 6 dígitos que recibiste';
      case 'password':
        return 'Entre 8 y 72 caracteres';
      case 'confirmar':
        return 'Repite la contraseña';
      default:
        return control.hasError('required') ? 'Campo obligatorio' : 'Máximo 100 caracteres';
    }
  }
}
