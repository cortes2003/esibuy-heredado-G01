import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';

import { AuthService } from '../../core/auth.service';
import { erroresDeCampo, mensajeDeError } from '../../core/mensaje-error';
import { Categoria } from '../../registro/registro-api';
import { RegistroApiService } from '../../registro/registro-api.service';
import { AVATARES_CON_IMAGEN, DatosPerfil, PerfilService, avatarPorDefecto, imagenDeAvatar } from '../perfil.service';

/** Mismas reglas que el backend: sin < > { } $ */
const TEXTO_SEGURO = /^[^<>{}$]*$/;

/** Formulario "Editar perfil" (HU-32.2). El email y el DNI se muestran pero no se pueden cambiar. */
@Component({
  selector: 'app-editar-perfil',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './editar-perfil.html',
  styleUrl: './editar-perfil.css',
})
export class EditarPerfil {
  private readonly perfilService = inject(PerfilService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly fb = inject(FormBuilder);
  private readonly registroApi = inject(RegistroApiService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly perfil = signal<DatosPerfil | null>(null);
  protected readonly avatares = signal<string[]>([]);
  protected readonly error = signal<string | null>(null);
  /** Códigos de error por campo que devuelve el backend (p. ej. MENOR_DE_EDAD) */
  protected readonly erroresServidor = signal<Record<string, string[]>>({});
  protected readonly guardando = signal(false);
  protected readonly esCliente = computed(() => {
    const rol = this.perfil()?.rol;
    return rol === 'CLIENTE' || rol === 'PREMIUM';
  });
  protected readonly categorias = signal<Categoria[]>([]);
  protected readonly seleccionCategorias = signal<ReadonlySet<string>>(new Set());
  private readonly categoriasConfirmadas = signal<ReadonlySet<string>>(new Set());
  protected readonly estadoCategorias = signal<'cargando' | 'listo' | 'error'>('cargando');
  protected readonly guardandoCategorias = signal(false);
  protected readonly errorCategorias = signal<string | null>(null);
  protected readonly mensajeCategorias = signal<string | null>(null);
  protected readonly cambiosCategorias = computed(() => {
    const seleccion = this.seleccionCategorias();
    const confirmadas = this.categoriasConfirmadas();
    return seleccion.size !== confirmadas.size || [...seleccion].some((id) => !confirmadas.has(id));
  });
  /** Del catálogo del backend, solo los que tienen imagen en el frontend. */
  protected readonly avataresDisponibles = computed(() =>
    this.avatares().filter((avatar) => AVATARES_CON_IMAGEN.includes(avatar)),
  );

  protected readonly formulario = this.fb.nonNullable.group({
    nombre: ['', [Validators.required, Validators.maxLength(50), Validators.pattern(TEXTO_SEGURO)]],
    apellidos: ['', [Validators.required, Validators.maxLength(100), Validators.pattern(TEXTO_SEGURO)]],
    telefono: ['', [Validators.pattern(/^(\d{9})?$/)]],
    fechaNacimiento: [''],
    avatar: ['', [Validators.required]],
    nombreComercial: ['', [Validators.maxLength(80), Validators.pattern(TEXTO_SEGURO)]],
  });

  constructor() {
    this.perfilService.avatares().subscribe((lista) => this.avatares.set(lista));
    this.perfilService.obtener().subscribe({
      next: (p) => {
        this.perfil.set(p);
        this.formulario.patchValue({
          nombre: p.nombre,
          apellidos: p.apellidos,
          telefono: p.telefono ?? '',
          fechaNacimiento: p.fechaNacimiento ?? '',
          avatar: p.avatar ?? '',
          nombreComercial: p.nombreComercial ?? '',
        });
        if (p.rol === 'VENDEDOR') {
          this.formulario.controls.nombreComercial.addValidators(Validators.required);
          this.formulario.controls.nombreComercial.updateValueAndValidity();
        }
        if (this.esCliente()) {
          this.cargarCategoriasFavoritas();
        }
      },
      error: (e) => this.error.set(mensajeDeError(e)),
    });
  }

  protected cargarCategoriasFavoritas(): void {
    if (!this.esCliente() || this.guardandoCategorias() || this.guardando()) {
      return;
    }
    this.estadoCategorias.set('cargando');
    this.errorCategorias.set(null);
    this.mensajeCategorias.set(null);
    forkJoin({
      categorias: this.registroApi.categorias(),
      favoritas: this.perfilService.obtenerCategoriasFavoritas(),
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ categorias, favoritas }) => {
          this.categorias.set(categorias);
          this.confirmarCategorias(favoritas.categoriasFavoritas);
          this.estadoCategorias.set('listo');
        },
        error: (e) => {
          this.estadoCategorias.set('error');
          this.errorCategorias.set(mensajeDeError(e, 'No se han podido cargar las categorías. Inténtalo de nuevo.'));
        },
      });
  }

  protected cambiarCategoria(id: string, seleccionada: boolean): void {
    if (this.estadoCategorias() !== 'listo' || this.guardandoCategorias() || this.guardando()
        || !this.categorias().some((categoria) => categoria.id === id)) {
      return;
    }
    const seleccion = new Set(this.seleccionCategorias());
    if (seleccionada) seleccion.add(id);
    else seleccion.delete(id);
    this.seleccionCategorias.set(seleccion);
    this.errorCategorias.set(null);
    this.mensajeCategorias.set(null);
  }

  protected guardarCategoriasFavoritas(): void {
    if (!this.esCliente() || this.estadoCategorias() !== 'listo' || this.guardandoCategorias()
        || this.guardando() || !this.cambiosCategorias()) {
      return;
    }
    const ids = this.categorias().filter((categoria) => this.seleccionCategorias().has(categoria.id))
      .map((categoria) => categoria.id);
    this.guardandoCategorias.set(true);
    this.errorCategorias.set(null);
    this.mensajeCategorias.set(null);
    this.perfilService.guardarCategoriasFavoritas(ids)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (respuesta) => {
          this.confirmarCategorias(respuesta.categoriasFavoritas);
          this.guardandoCategorias.set(false);
          this.mensajeCategorias.set('Categorías favoritas guardadas.');
        },
        error: (e) => {
          this.guardandoCategorias.set(false);
          const inexistente = erroresDeCampo(e)['categoriasFavoritas']?.includes('CATEGORIA_INEXISTENTE');
          this.errorCategorias.set(inexistente
            ? 'Una de las categorías ya no está disponible. Vuelve a cargar la lista y revisa tu selección.'
            : mensajeDeError(e, 'No se han podido guardar las categorías. Inténtalo de nuevo.'));
        },
      });
  }

  private confirmarCategorias(ids: readonly string[]): void {
    const existentes = new Set(this.categorias().map((categoria) => categoria.id));
    const seleccion = new Set(ids.filter((id) => existentes.has(id)));
    this.seleccionCategorias.set(seleccion);
    this.categoriasConfirmadas.set(new Set(seleccion));
  }

  /** Con el avatar por defecto del backend (que no está en el catálogo) se marca el azul, que es el que se muestra. */
  protected estaElegido(avatar: string, p: DatosPerfil): boolean {
    const actual = this.formulario.controls.avatar.value;
    return actual === avatar || (!AVATARES_CON_IMAGEN.includes(actual) && avatar === avatarPorDefecto(p.rol));
  }

  protected imagenDe(avatar: string, p: DatosPerfil): string {
    return imagenDeAvatar(avatar, p.rol);
  }

  protected elegirAvatar(avatar: string): void {
    this.formulario.controls.avatar.setValue(avatar);
    this.formulario.controls.avatar.markAsDirty();
  }

  protected invalido(campo: 'nombre' | 'apellidos' | 'telefono' | 'nombreComercial'): boolean {
    const control = this.formulario.controls[campo];
    return control.touched && control.invalid;
  }

  protected tieneError(campo: string, codigo: string): boolean {
    return this.erroresServidor()[campo]?.includes(codigo) ?? false;
  }

  protected guardar(): void {
    if (this.guardandoCategorias()) {
      return;
    }
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }
    const v = this.formulario.getRawValue();
    this.guardando.set(true);
    this.error.set(null);
    this.erroresServidor.set({});
    this.perfilService
      .modificar({
        nombre: v.nombre.trim(),
        apellidos: v.apellidos.trim(),
        telefono: v.telefono || null,
        fechaNacimiento: v.fechaNacimiento || null,
        avatar: v.avatar,
        nombreComercial: v.nombreComercial.trim() || null,
      })
      .subscribe({
        next: async () => {
          await this.auth.restaurarSesion(); // la cabecera se actualiza con el nombre y el avatar nuevos
          await this.router.navigateByUrl('/perfil');
        },
        error: (e) => {
          this.guardando.set(false);
          this.error.set(mensajeDeError(e));
          this.erroresServidor.set(erroresDeCampo(e));
        },
      });
  }
}
