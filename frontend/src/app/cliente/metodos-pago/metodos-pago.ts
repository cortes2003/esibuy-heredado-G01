import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';

import { DialogoConfirmacion } from '../../admin/dialogo-confirmacion/dialogo-confirmacion';
import { MetodoPago, MetodoPagoService, TipoMetodoPago } from '../metodo-pago.service';

// La tarjeta vale hasta el final del mes indicado: "10/26" vale octubre de 2026 entero
function tarjetaNoCaducada(control: AbstractControl): ValidationErrors | null {
  const partes = /^(0[1-9]|1[0-2])\/(\d{2})$/.exec(control.value ?? '');
  if (!partes) {
    return null; // el formato ya lo comprueba Validators.pattern
  }
  const hoy = new Date();
  const mesTarjeta = (2000 + Number(partes[2])) * 12 + (Number(partes[1]) - 1);
  const mesActual = hoy.getFullYear() * 12 + hoy.getMonth();
  return mesTarjeta < mesActual ? { caducada: true } : null;
}

// HU-24.1 Ver, HU-24.2 Añadir y HU-24.3 Eliminar métodos de pago
@Component({
  selector: 'app-metodos-pago',
  imports: [ReactiveFormsModule, DialogoConfirmacion],
  templateUrl: './metodos-pago.html',
  styleUrl: './metodos-pago.css',
})
export class MetodosPago implements OnInit {
  private readonly servicio = inject(MetodoPagoService);
  private readonly fb = inject(FormBuilder);

  readonly tipo = signal<TipoMetodoPago>('TARJETA');
  readonly contacto = this.fb.nonNullable.control('', Validators.required);

  cambiarTipo(valor: string): void {
    this.tipo.set(valor as TipoMetodoPago);
    this.formulario.reset();
    this.contacto.reset();
    this.contacto.setValidators(valor === 'PAYPAL'
      ? [Validators.required, Validators.email, Validators.maxLength(254)]
      : [Validators.required, Validators.pattern(/^(?:\+34)?[67]\d{8}$/)]);
    this.contacto.updateValueAndValidity();
  }

  normalizarContacto(): void {
    if (this.tipo() === 'BIZUM') this.contacto.setValue(this.contacto.value.replace(/ /g, ''));
  }

  readonly metodos = signal<MetodoPago[]>([]);
  readonly cargando = signal(true);
  readonly error = signal<string | null>(null);
  readonly aviso = signal<string | null>(null);
  readonly mostrarFormulario = signal(false);
  readonly enviando = signal(false);
  readonly eliminando = signal<string | null>(null);
  readonly metodoAEliminar = signal<MetodoPago | null>(null);

  readonly formulario = this.fb.nonNullable.group({
    titular: ['', [Validators.required, Validators.maxLength(100)]],
    numeroTarjeta: ['', [Validators.required, Validators.pattern(/^[\d\s-]{12,23}$/)]],
    caducidad: ['', [Validators.required, Validators.pattern(/^(0[1-9]|1[0-2])\/\d{2}$/), tarjetaNoCaducada]],
    cvv: ['', [Validators.required, Validators.pattern(/^\d{3,4}$/)]],
  });

  ngOnInit(): void {
    this.servicio.listar().subscribe({
      next: (metodos) => {
        this.metodos.set(metodos);
        this.cargando.set(false);
      },
      error: (e) => {
        this.mostrarError(e);
        this.cargando.set(false);
      },
    });
  }

  abrirFormulario(): void {
    this.aviso.set(null);
    this.error.set(null);
    this.mostrarFormulario.set(true);
  }

  cancelar(): void {
    this.formulario.reset();
    this.contacto.reset();
    this.mostrarFormulario.set(false);
  }

  invalido(campo: 'titular' | 'numeroTarjeta' | 'caducidad' | 'cvv'): boolean {
    const control = this.formulario.controls[campo];
    return control.invalid && control.touched;
  }

  guardar(): void {
    this.normalizarContacto();
    if (this.tipo() === 'TARJETA' ? this.formulario.invalid : this.contacto.invalid) {
      this.contacto.markAsTouched();
      this.formulario.markAllAsTouched();
      return;
    }
    this.enviando.set(true);
    this.error.set(null);
    this.servicio.anadir(this.datosDeAlta()).subscribe({
      next: (metodo) => {
        this.metodos.update((lista) => [...lista, metodo]);
        // Se vacía el formulario: el número y el CVV no se quedan en la página
        this.contacto.reset();
        this.formulario.reset();
        this.mostrarFormulario.set(false);
        this.enviando.set(false);
        this.aviso.set(`Método ${metodo.descripcion ?? metodo.ultimosDigitos} añadido.`);
      },
      error: (e) => {
        this.contacto.reset();
        this.formulario.controls.numeroTarjeta.reset();
        this.formulario.controls.cvv.reset();
        this.mostrarError(e);
        this.enviando.set(false);
      },
    });
  }

  confirmarEliminar(metodo: MetodoPago): void {
    this.eliminando.set(metodo.id);
    this.error.set(null);
    this.aviso.set(null);
    this.servicio.eliminar(metodo.id).subscribe({
      next: () => {
        this.metodos.update((lista) => lista.filter((m) => m.id !== metodo.id));
        this.metodoAEliminar.set(null);
        this.eliminando.set(null);
        this.aviso.set(`Método ${metodo.descripcion ?? metodo.ultimosDigitos} eliminado.`);
      },
      error: (e) => {
        this.mostrarError(e);
        this.metodoAEliminar.set(null);
        this.eliminando.set(null);
      },
    });
  }

  private mostrarError(e: unknown): void {
    const mensaje = e instanceof HttpErrorResponse ? e.error?.mensaje : null;
    this.error.set(mensaje ?? 'No se ha podido completar la operación. Inténtalo de nuevo.');
  }

  /** Solo se envían los campos del método elegido. */
  private datosDeAlta() {
    if (this.tipo() === 'TARJETA') {
      return this.formulario.getRawValue();
    }
    if (this.tipo() === 'PAYPAL') {
      return { tipo: 'PAYPAL' as const, correo: this.contacto.value.trim() };
    }
    return { tipo: 'BIZUM' as const, telefono: this.contacto.value };
  }
}
