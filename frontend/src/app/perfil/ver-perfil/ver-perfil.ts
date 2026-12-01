import { DatePipe } from '@angular/common';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { forkJoin } from 'rxjs';

import { Categoria } from '../../registro/registro-api';
import { RegistroApiService } from '../../registro/registro-api.service';

import { erroresDeCampo, mensajeDeError } from '../../core/mensaje-error';
import { DatosPerfil, PerfilService, imagenDeAvatar } from '../perfil.service';
import { AuthService } from '../../core/auth.service';
import { Direccion, DireccionService, lineaCalle } from '../../direcciones/direccion.service';
import { DialogoConfirmacion } from '../../admin/dialogo-confirmacion/dialogo-confirmacion';
import { MetodosPago } from '../../cliente/metodos-pago/metodos-pago';
import { FactoresPerfil } from '../factores-perfil/factores-perfil';

/** Página "Mi perfil". Muestra los datos que corresponden al rol del usuario. */
@Component({
  selector: 'app-ver-perfil',
  imports: [RouterLink, DatePipe, DialogoConfirmacion, MetodosPago, FactoresPerfil],
  templateUrl: './ver-perfil.html',
  styleUrl: './ver-perfil.css',
})
export class VerPerfil {
  protected readonly perfilService = inject(PerfilService);
  private readonly registroApi = inject(RegistroApiService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly perfil = signal<DatosPerfil | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly esCliente = computed(() => {
    const rol = this.perfil()?.rol;
    return rol === 'CLIENTE' || rol === 'PREMIUM';
  });
  protected readonly imagen = computed(() => imagenDeAvatar(this.perfil()?.avatar, this.perfil()?.rol));
  protected readonly tipoCuenta = computed(() => {
    switch (this.perfil()?.rol) {
      case 'PREMIUM':
        return 'Cliente Premium';
      case 'CLIENTE':
        return 'Cliente Estándar';
      case 'VENDEDOR':
        return 'Vendedor';
      case 'ADMIN':
        return 'Administrador';
      default:
        return '';
    }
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

  constructor() {
    this.perfilService.obtener().subscribe({
      next: (perfil) => {
        this.perfil.set(perfil);
        if (this.esCliente()) {
          this.cargarDirecciones();
          this.cargarCategoriasFavoritas();
        }
      },
      error: (e) => this.error.set(mensajeDeError(e)),
    });
  }

  protected cargarCategoriasFavoritas(): void {
    if (!this.esCliente() || this.guardandoCategorias()) {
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
    if (this.estadoCategorias() !== 'listo' || this.guardandoCategorias()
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
        || !this.cambiosCategorias()) {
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

  private readonly direccionService = inject(DireccionService);

  protected readonly direcciones = signal<Direccion[]>([]);
  protected readonly cargandoDirecciones = signal(true);
  protected readonly errorDirecciones = signal<string | null>(null);
  /** Id de la dirección cuyo borrado se está confirmando */
  protected readonly confirmandoBorrado = signal<string | null>(null);
  protected readonly lineaCalle = lineaCalle;

  private cargarDirecciones(): void {
    this.direccionService.listar().subscribe({
      next: (lista) => {
        this.direcciones.set(lista);
        this.cargandoDirecciones.set(false);
      },
      error: (e) => {
        this.errorDirecciones.set(mensajeDeError(e));
        this.cargandoDirecciones.set(false);
      },
    });
  }

  protected eliminarDireccion(direccion: Direccion): void {
    this.confirmandoBorrado.set(null);
    this.errorDirecciones.set(null);
    this.direccionService.eliminar(direccion.id).subscribe({
      next: () => this.cargarDirecciones(),
      // Un 409 si la dirección está en un pedido en curso
      error: (e) => this.errorDirecciones.set(mensajeDeError(e)),
    });
  }

  private readonly auth = inject(AuthService);

  protected readonly mensajeExito = signal<string | null>(null);
  protected readonly confirmandoBaja = signal(false);
  protected readonly procesando = signal(false);

  protected confirmarBaja(): void {
    this.confirmandoBaja.set(false);
    this.procesando.set(true);
    this.error.set(null);
    this.perfilService.dejarPremium().subscribe({
      next: (respuesta) => {
        this.perfil.set(respuesta.perfil);
        const quitados = respuesta.productosQuitadosDelCarrito;
        this.mensajeExito.set(
          quitados > 0
            ? `Has vuelto al plan estándar. Hemos quitado de tu carrito ${quitados} producto(s) solo para Premium.`
            : 'Has vuelto al plan estándar.',
        );
        this.procesando.set(false);
        this.auth.restaurarSesion().catch(() => {
          // El cambio de plan ya está hecho; si falla el refresco, la sesión se actualizará en la próxima carga.
        });
      },
      error: (e) => {
        this.procesando.set(false);
        this.error.set(mensajeDeError(e));
      },
  });
}

  protected readonly confirmandoBajaCuenta = signal(false);
  protected readonly procesandoBajaCuenta = signal(false);
  protected readonly errorBajaCuenta = signal<string | null>(null);
  protected readonly cuentaEliminada = signal(false);
  protected readonly mensajeBajaCuenta = computed(() =>
    this.perfil()?.rol === 'VENDEDOR'
      ? 'Se eliminarán tu cuenta y todos tus productos de la plataforma. Esta acción no se puede deshacer.'
      : 'Se eliminarán tu cuenta y tus datos y Perderás el acceso a tus pedidos; Esta acción no se puede deshacer.',
  );

  protected confirmarBajaCuenta(): void {
    this.procesandoBajaCuenta.set(true);
    this.errorBajaCuenta.set(null);
    this.perfilService.darseDeBaja().subscribe({
      next: () => {
        this.auth.cuentaEliminada();
        this.perfil.set(null);
        this.confirmandoBajaCuenta.set(false);
        this.procesandoBajaCuenta.set(false);
        this.cuentaEliminada.set(true);
      },
      error: (e) => {
        this.confirmandoBajaCuenta.set(false);
        this.procesandoBajaCuenta.set(false);
        this.errorBajaCuenta.set(mensajeDeError(e));
      },
    });
  }
}