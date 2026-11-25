import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { DosFactoresApiService, ErrorDosFactores, EstadoFactores } from '../../seguridad/dos-factores-api.service';

// Textos para los códigos de validación que devuelve el backend (400).
const TEXTOS_DE_VALIDACION: Record<string, string> = {
  OBLIGATORIO: 'Este campo es obligatorio.',
  CONTRASENA_INCORRECTA: 'La contraseña no es correcta.',
  CODIGO_INCORRECTO: 'El código no es correcto.',
};

// Qué operación está en curso y en qué paso: 'contrasena' (se pide la contraseña, y para el 3FA se manda un código al correo) y
// 'codigo' (se escribe el código para confirmar).
type Operacion = 'dos-factores-desactivar' | 'tercer-factor-activar' | 'tercer-factor-desactivar';
type Paso = 'contrasena' | 'codigo';

// Seguridad de la cuenta en «Mi perfil» (HU-14): estado de la verificación en dos pasos (aplicación autenticadora) y del código por
// correo, con los botones para activarlos o desactivarlos. Un administrador o un vendedor los tienen obligatorios: ven su estado
// pero NO los botones (y el servidor lo vuelve a comprobar). La contraseña y los códigos solo viven en memoria mientras se escriben.
@Component({
  selector: 'app-factores-perfil',
  imports: [FormsModule, RouterLink],
  template: `
    <section class="factores" aria-labelledby="titulo-factores">
      <h3 id="titulo-factores">Seguridad de la cuenta</h3>
      @if (estado(); as e) {
        <ul class="lista-factores">
          <li class="factor">
            <div>
              <strong>Verificación en dos pasos</strong>
              <span class="estado" [class.activo]="e.dosFactoresActivo" id="estado-dos-factores">
                {{ e.dosFactoresActivo ? 'Activada' : 'Desactivada' }}{{ e.dosFactoresObligatorio ? ' · obligatoria' : '' }}
              </span>
              <p class="ayuda">Un código de 6 dígitos de una aplicación autenticadora, además de tu contraseña.</p>
            </div>
            @if (!e.dosFactoresObligatorio) {
              @if (e.dosFactoresActivo) {
                <button type="button" class="btn btn-ghost" id="desactivar-dos-factores" (click)="empezar('dos-factores-desactivar')">
                  Desactivar
                </button>
              } @else {
                <a routerLink="/cuenta/seguridad" class="btn btn-coral" id="activar-dos-factores">Activar</a>
              }
            }
          </li>
          <li class="factor">
            <div>
              <strong>Código por correo</strong>
              <span class="estado" [class.activo]="e.tercerFactorActivo" id="estado-tercer-factor">
                {{ e.tercerFactorActivo ? 'Activado' : 'Desactivado' }}{{ e.tercerFactorObligatorio ? ' · obligatorio' : '' }}
              </span>
              <p class="ayuda">Un código de un solo uso que te enviamos al correo en cada inicio de sesión.</p>
            </div>
            @if (!e.tercerFactorObligatorio) {
              @if (e.tercerFactorActivo) {
                <button type="button" class="btn btn-ghost" id="desactivar-tercer-factor" (click)="empezar('tercer-factor-desactivar')">
                  Desactivar
                </button>
              } @else {
                <button type="button" class="btn btn-coral" id="activar-tercer-factor" (click)="empezar('tercer-factor-activar')">
                  Activar
                </button>
              }
            }
          </li>
        </ul>
      } @else if (error() && !operacion()) {
        <p class="error-factores" aria-live="polite">{{ error() }}</p>
        <button type="button" class="btn btn-ghost" (click)="cargar()">Reintentar</button>
      } @else if (!operacion()) {
        <p class="cargando" aria-live="polite">Cargando…</p>
      }

      @if (mensaje(); as texto) {
        <p class="exito" aria-live="polite" id="mensaje-factores">{{ texto }}</p>
      }

      @if (operacion(); as op) {
        <div class="tarjeta-operacion">
          <p class="ceja">Confirmación de seguridad</p>
          <h3 class="titulo-operacion">{{ titulo(op) }}</h3>
          <form (submit)="enviar($event)" id="formulario-factores">
            @if (paso() === 'contrasena') {
              <p class="intro">
                {{ op === 'dos-factores-desactivar'
                  ? 'Para desactivarla escribe tu contraseña y un código de tu aplicación autenticadora (o de recuperación).'
                  : 'Por seguridad, escribe tu contraseña. Te enviaremos un código al correo para confirmar el cambio.' }}
              </p>
              <div class="campo-grupo">
                <label class="campo">
                  Contraseña
                  <span class="entrada">
                    <svg viewBox="0 0 20 20" aria-hidden="true">
                      <path d="M6 9V7a4 4 0 0 1 8 0v2M5 9h10v8H5V9Z" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linejoin="round" />
                    </svg>
                    <input type="password" name="contrasena" autocomplete="current-password" required placeholder="Tu contraseña actual" [(ngModel)]="contrasena" />
                  </span>
                </label>
                @for (texto of mensajesCampo('contrasena'); track texto) {
                  <p class="error-campo">{{ texto }}</p>
                }
              </div>
            }
            @if (paso() === 'codigo' || op === 'dos-factores-desactivar') {
              @if (op !== 'dos-factores-desactivar') {
                <p class="intro">Te hemos enviado un código de 6 dígitos a tu correo. Caduca a los 10 minutos.</p>
              }
              <div class="campo-grupo">
                <label class="campo">
                  {{ op === 'dos-factores-desactivar' ? 'Código de verificación' : 'Código recibido por correo' }}
                  <span class="entrada">
                    <svg viewBox="0 0 20 20" aria-hidden="true">
                      <path d="M3 6.5 10 11l7-4.5M4 15h12V5H4v10Z" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linejoin="round" />
                    </svg>
                    <input
                      type="text"
                      name="codigo"
                      autocomplete="one-time-code"
                      spellcheck="false"
                      [attr.inputmode]="op === 'dos-factores-desactivar' ? 'text' : 'numeric'"
                      maxlength="24"
                      required
                      placeholder="123 456"
                      [(ngModel)]="codigo"
                    />
                  </span>
                </label>
                @for (texto of mensajesCampo('codigo'); track texto) {
                  <p class="error-campo">{{ texto }}</p>
                }
              </div>
            }
            @if (error(); as texto) {
              <p class="error" role="alert">{{ texto }}</p>
            }
            <button type="submit" class="btn btn-coral btn-ancho" [disabled]="enviando()">
              {{ enviando() ? 'Comprobando…' : textoDelBoton(op) }}
            </button>
            @if (paso() === 'codigo' && op !== 'dos-factores-desactivar') {
              <button type="button" class="olvido" [disabled]="enviando()" (click)="reenviar()">No me ha llegado: enviar otro código</button>
            }
            <button type="button" class="btn btn-ghost btn-ancho" (click)="cancelar()">Cancelar</button>
          </form>
        </div>
      }
    </section>
  `,
  styles: `
    .factores { margin-top: 1.5rem; }
    .lista-factores { list-style: none; padding: 0; margin: 0; display: grid; gap: 0.75rem; }
    .factor { display: flex; justify-content: space-between; align-items: center; gap: 1rem; padding: 0.75rem 1rem;
      border: 1px solid var(--borde, #d8dde6); border-radius: 8px; }
    .estado { margin-left: 0.5rem; font-size: 0.85rem; opacity: 0.75; }
    .estado.activo { opacity: 1; font-weight: 600; }
    .ayuda { margin: 0.25rem 0 0; font-size: 0.9rem; }
    .tarjeta-operacion { margin-top: 1rem; padding: 1.5rem 1.4rem 1.3rem; background: var(--paper); border-radius: 1.2rem;
      box-shadow: var(--shadow); max-width: 28rem; }
    .ceja { margin: 0 0 0.35rem; color: var(--coral); font-size: 0.72rem; font-weight: 800; letter-spacing: 0.08em; text-transform: uppercase; }
    .titulo-operacion { margin: 0; font-size: 1.3rem; letter-spacing: -0.02em; }
    .intro { margin: 0.35rem 0 1.1rem; color: var(--muted); font-size: 0.95rem; }
    form { display: grid; gap: 0.9rem; }
    .campo-grupo { display: grid; gap: 0.35rem; }
    .campo { display: grid; gap: 0.35rem; font-size: 0.82rem; font-weight: 700; }
    .entrada { position: relative; display: block; }
    .entrada svg { position: absolute; left: 0.9rem; top: 50%; width: 1.05rem; height: 1.05rem; transform: translateY(-50%); color: #9a958c; }
    .entrada input { width: 100%; border: 1px solid var(--line); border-radius: 999px; padding: 0.85rem 1rem 0.85rem 2.5rem;
      background: white; color: var(--ink); }
    .entrada input:focus { outline: 2px solid var(--coral-soft); border-color: #f0b9a8; }
    .error, .error-campo { color: #a3281c; font-size: 0.82rem; font-weight: 600; }
    .error { margin: 0; padding: 0.75rem 0.95rem; background: #fdecea; border-radius: 0.85rem; }
    .olvido { justify-self: end; border: 0; background: none; padding: 0; color: var(--coral); font-size: 0.84rem; font-weight: 700; cursor: pointer; }
    .olvido:hover, .olvido:focus-visible { text-decoration: underline; }
    .olvido:disabled { opacity: 0.6; cursor: not-allowed; }
    .btn-ancho { width: 100%; }
  `,
})
export class FactoresPerfil {
  private readonly api = inject(DosFactoresApiService);

  readonly estado = signal<EstadoFactores | null>(null);
  readonly operacion = signal<Operacion | null>(null);
  readonly paso = signal<Paso>('contrasena');
  readonly enviando = signal(false);
  readonly error = signal<string | null>(null);
  readonly erroresCampo = signal<Record<string, string[]>>({});
  readonly mensaje = signal<string | null>(null);

  contrasena = '';
  codigo = '';

  constructor() {
    void this.cargar();
  }

  async cargar(): Promise<void> {
    this.error.set(null);
    try {
      this.estado.set(await this.api.factores());
    } catch (error) {
      this.mostrar(error);
    }
  }

  empezar(operacion: Operacion): void {
    this.limpiar();
    this.mensaje.set(null);
    this.operacion.set(operacion);
  }

  cancelar(): void {
    this.limpiar();
    this.operacion.set(null);
  }

  titulo(operacion: Operacion): string {
    if (operacion === 'dos-factores-desactivar') {
      return 'Desactivar la verificación en dos pasos';
    }
    return operacion === 'tercer-factor-activar' ? 'Activar el código por correo' : 'Desactivar el código por correo';
  }

  textoDelBoton(operacion: Operacion): string {
    if (operacion === 'dos-factores-desactivar') {
      return 'Desactivar';
    }
    if (this.paso() === 'contrasena') {
      return 'Enviar código al correo';
    }
    return operacion === 'tercer-factor-activar' ? 'Activar' : 'Desactivar';
  }

  mensajesCampo(campo: string): string[] {
    return (this.erroresCampo()[campo] ?? []).map((codigo) => TEXTOS_DE_VALIDACION[codigo] ?? 'El valor no es válido.');
  }

  async enviar(evento: Event): Promise<void> {
    evento.preventDefault();
    const operacion = this.operacion();
    if (this.enviando() || operacion === null) {
      return;
    }
    this.error.set(null);
    this.erroresCampo.set({});
    this.enviando.set(true);
    try {
      if (operacion === 'dos-factores-desactivar') {
        await this.api.desactivarDosFactores(this.contrasena, this.codigo);
        await this.terminar('La verificación en dos pasos se ha desactivado.');
      } else if (this.paso() === 'contrasena') {
        await this.api.pedirCodigoTercerFactor(this.contrasena);
        this.contrasena = '';
        this.codigo = '';
        this.paso.set('codigo');
      } else if (operacion === 'tercer-factor-activar') {
        await this.api.activarTercerFactor(this.codigo);
        await this.terminar('El código por correo se ha activado.');
      } else {
        await this.api.desactivarTercerFactor(this.codigo);
        await this.terminar('El código por correo se ha desactivado.');
      }
    } catch (error) {
      this.mostrar(error);
    } finally {
      this.enviando.set(false);
    }
  }

  async reenviar(): Promise<void> {
    if (this.enviando()) {
      return;
    }
    this.error.set(null);
    this.enviando.set(true);
    try {
      await this.api.reenviarCodigoTercerFactor();
      this.mensaje.set('Te hemos enviado un código nuevo. El anterior ya no vale.');
    } catch (error) {
      this.mostrar(error);
    } finally {
      this.enviando.set(false);
    }
  }

  private async terminar(texto: string): Promise<void> {
    this.limpiar();
    this.operacion.set(null);
    this.mensaje.set(texto);
    await this.cargar();
  }

  private mostrar(error: unknown): void {
    if (!(error instanceof ErrorDosFactores)) {
      throw error;
    }
    if (error.tipo === 'validacion') {
      this.erroresCampo.set(error.errores);
    } else {
      this.error.set(error.message);
    }
  }

  private limpiar(): void {
    this.contrasena = '';
    this.codigo = '';
    this.error.set(null);
    this.erroresCampo.set({});
    this.paso.set('contrasena');
  }
}
