
import {
  Component,
  Input,
  Output,
  EventEmitter,
  inject,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Usuario, DatosModificacion } from '../admin.service';
import { CategoriaService, Categoria } from '../categoria.service';

@Component({
  selector: 'app-user-edit',
  imports: [FormsModule],
  templateUrl: './user-edit.html',
  styleUrls: ['../admin-shared.css', './user-edit.css'],
})
export class UserEdit {
  private categoriaService = inject(CategoriaService);

  @Output() guardar = new EventEmitter<{
    id: string;
    datos: DatosModificacion;
  }>();

  @Output() cancelar = new EventEmitter<void>();

  @Input() errorServidor = '';

  original: Usuario | null = null;
  form: DatosModificacion | null = null;

  error = '';
  errorDni = '';

  categorias = signal<Categoria[]>([]);

  // Avatares disponibles en el backend
  readonly avatares = [
    'avatar-01',
    'avatar-02',
    'avatar-03',
    'avatar-04',
  ];

  // Cargar usuario al abrir el formulario
  @Input() set usuario(u: Usuario | null) {
    this.original = u;
    this.error = '';
    this.errorDni = '';

    this.form = u
      ? {
          nombre: u.nombre ?? '',
          apellidos: u.apellidos ?? '',

          // No mostrar el DNI actual.
          // Si se deja vacio, se conserva el anterior.
          dni: '',

          telefono: u.telefono ?? '',
          sede: u.sede ?? '',
          fechaNacimiento: u.fechaNacimiento ?? null,
          nombreComercial: u.nombreComercial ?? '',
          categoriaPrincipalId: u.categoriaPrincipalId ?? '',
          avatar: u.avatar ?? '',
        }
      : null;

    if (
      u &&
      this.esVendedor &&
      this.categorias().length === 0
    ) {
      this.categoriaService
        .listar()
        .subscribe((c) => this.categorias.set(c));
    }
  }

  get esAdmin(): boolean {
    return this.original?.roles.includes('ADMIN') ?? false;
  }

  get esVendedor(): boolean {
    return this.original?.roles.includes('VENDEDOR') ?? false;
  }

  get esCliente(): boolean {
    return (
      this.original?.roles.includes('CLIENTE') ||
      this.original?.roles.includes('PREMIUM')
    ) ?? false;
  }

  get carpetaAvatares(): string {
    return this.esVendedor ? 'vendedores' : 'clientes';
  }

  // HU-12: Validacion del formato del DNI
  validarDni(): boolean {
    const dni = this.form?.dni?.trim() ?? '';

    this.errorDni = '';

    // Si no se introduce otro DNI, conservar el actual
    if (!dni) {
      return true;
    }

    // DNI: ocho numeros y una letra
    const formatoDni = /^\d{8}[A-Za-z]$/;

    // Los vendedores tambien pueden tener CIF
    const formatoCif =
      /^[ABCDEFGHJNPQRSUVW]\d{7}[0-9A-J]$/i;

    const valido =
      formatoDni.test(dni) ||
      (this.esVendedor && formatoCif.test(dni));

    if (!valido) {
      this.errorDni = this.esVendedor
        ? 'Introduce un DNI de 8 números y una letra, o un CIF válido.'
        : 'Introduce un DNI válido: 8 números y una letra.';
    }

    return valido;
  }

  // Guardar modificaciones del usuario
  onGuardar(): void {
    if (!this.original || !this.form) {
      return;
    }

    this.error = '';

    // Comprobar DNI antes de enviar al backend
    if (!this.validarDni()) {
      return;
    }

    const dni = this.form.dni?.trim() ?? '';

    // Nombre y apellidos obligatorios
    if (
      !this.form.nombre.trim() ||
      !this.form.apellidos.trim()
    ) {
      this.error =
        'El nombre y los apellidos son obligatorios.';
      return;
    }

    // Telefono: exactamente 9 numeros
    if (
      this.form.telefono &&
      !/^\d{9}$/.test(this.form.telefono)
    ) {
      this.error =
        'El teléfono debe tener exactamente 9 números.';
      return;
    }

    // Nombre comercial obligatorio para vendedores
    if (
      this.esVendedor &&
      !this.form.nombreComercial.trim()
    ) {
      this.error =
        'El nombre comercial es obligatorio.';
      return;
    }

    // Enviar datos al backend
    this.guardar.emit({
      id: this.original.id,
      datos: {
        ...this.form,

        // null significa que no se modifica el DNI
        dni: dni || null,

        fechaNacimiento:
          this.form.fechaNacimiento ? this.form.fechaNacimiento : null,
      },
    });
  }

  onCancelar(): void {
    this.cancelar.emit();
  }

  // Solo cierra el clic en el fondo, no el que llega desde dentro del formulario
  onClicFondo(evento: Event): void {
    if (evento.target === evento.currentTarget) {
      this.onCancelar();
    }
  }

  // Escape cierra el modal
  onTecla(evento: KeyboardEvent): void {
    if (evento.key === 'Escape') {
      evento.stopPropagation();
      this.onCancelar();
    }
  }
}
