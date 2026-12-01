import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { Observable, switchMap } from 'rxjs';

import { erroresDeCampo, mensajeDeError } from '../../core/mensaje-error';
import { DatosDireccion, DireccionService } from '../direccion.service';
import { CampoDireccion, mensajeCampo, validadoresDe } from '../reglas-direccion';

/** Alta y edición de una dirección. */
@Component({
  selector: 'app-formulario-direccion',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './formulario-direccion.html',
  styleUrl: './formulario-direccion.css',
})
export class FormularioDireccion {
  private readonly servicio = inject(DireccionService);
  private readonly router = inject(Router);
  private readonly fb = inject(FormBuilder);

  private readonly ruta = inject(ActivatedRoute).snapshot;
  /** null = alta; con valor = edición */
  protected readonly id = this.ruta.paramMap.get('id');
  /** Al guardar o cancelar se vuelve al perfil si se llegó desde allí (?volver=perfil) */
  protected readonly urlVuelta = this.ruta.queryParamMap.get('volver') === 'perfil' ? '/perfil' : '/direcciones';
  protected readonly error = signal<string | null>(null);
  protected readonly guardando = signal(false);
  /** Siempre hay una predeterminada: la actual no se puede desmarcar, solo elegir otra */
  protected readonly yaEsPredeterminada = signal(false);

  protected readonly formulario = this.fb.nonNullable.group({
    destinatario: ['', validadoresDe('destinatario')],
    calle: ['', validadoresDe('calle')],
    numero: ['', validadoresDe('numero')],
    pisoPuerta: ['', validadoresDe('pisoPuerta')],
    codigoPostal: ['', validadoresDe('codigoPostal')],
    ciudad: ['', validadoresDe('ciudad')],
    provincia: ['', validadoresDe('provincia')],
    predeterminada: [false],
  });

  /** Errores por campo que ha devuelto el servidor ({campo: [códigos]}); se quitan al cambiar ese campo */
  protected readonly erroresServidor = signal<Record<string, string[]>>({});

  constructor() {
    const campos: CampoDireccion[] = ['destinatario', 'calle', 'numero', 'pisoPuerta', 'codigoPostal', 'ciudad', 'provincia'];
    for (const campo of campos) {
      this.formulario.controls[campo].valueChanges.subscribe(() => {
        if (this.erroresServidor()[campo]) {
          this.erroresServidor.update(({ [campo]: _quitado, ...resto }) => resto);
        }
      });
    }
    if (this.id) {
      this.servicio.obtener(this.id).subscribe({
        next: (d) => {
          this.formulario.patchValue({ ...d, pisoPuerta: d.pisoPuerta ?? '' });
          if (d.predeterminada) {
            this.yaEsPredeterminada.set(true);
            this.formulario.controls.predeterminada.disable();
          }
        },
        error: (e) => this.error.set(mensajeDeError(e)),
      });
    }
  }

  protected invalido(campo: CampoDireccion): boolean {
    return this.mensaje(campo) !== null;
  }

  /** Mensaje junto al campo: el del navegador (si ya se ha tocado) o, si no, el que devolvió el servidor */
  protected mensaje(campo: CampoDireccion): string | null {
    const control = this.formulario.controls[campo];
    if (control.touched && control.invalid) {
      return mensajeCampo(campo, control.errors);
    }
    const codigo = this.erroresServidor()[campo]?.[0];
    return codigo ? mensajeCampo(campo, { [codigo]: true }) : null;
  }

  protected guardar(): void {
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }
    const v = this.formulario.getRawValue();
    const datos: DatosDireccion = {
      ...v,
      destinatario: v.destinatario.trim(),
      calle: v.calle.trim(),
      numero: v.numero.trim(),
      pisoPuerta: v.pisoPuerta.trim() || null,
      ciudad: v.ciudad.trim(),
      provincia: v.provincia.trim(),
    };
    const peticion: Observable<unknown> = this.id ? this.editar(this.id, datos) : this.servicio.crear(datos);

    this.guardando.set(true);
    this.error.set(null);
    this.erroresServidor.set({});
    peticion.subscribe({
      next: () => {
        void this.router.navigateByUrl(this.urlVuelta);
      },
      error: (e) => {
        this.guardando.set(false);
        this.erroresServidor.set(erroresDeCampo(e));
        this.error.set(mensajeDeError(e)); // 409 si está en un pedido en curso o se ha llegado al límite
      },
    });
  }

  /**
   * El PUT no cambia la marca de predeterminada: va en su propia petición. Si solo se ha marcado la casilla, no se
   * envía el PUT, porque una dirección usada en un pedido en curso no se puede modificar pero sí marcar.
   */
  private editar(id: string, datos: DatosDireccion): Observable<unknown> {
    const marcar = datos.predeterminada && !this.yaEsPredeterminada();
    const datosCambiados = Object.entries(this.formulario.controls)
      .some(([campo, control]) => campo !== 'predeterminada' && control.dirty);
    if (marcar && !datosCambiados) {
      return this.servicio.marcarPredeterminada(id);
    }
    const modificar = this.servicio.modificar(id, datos);
    return marcar ? modificar.pipe(switchMap(() => this.servicio.marcarPredeterminada(id))) : modificar;
  }
}