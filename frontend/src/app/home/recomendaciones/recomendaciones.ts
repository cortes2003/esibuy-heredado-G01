import { ChangeDetectionStrategy, Component, computed, effect, inject, signal } from '@angular/core';
import { AuthService } from '../../core/auth.service';
import { ProductoCliente } from '../../cliente/catalogo.service';
import { TarjetaProducto } from '../../cliente/tarjeta-producto/tarjeta-producto';
import { FavoritosService } from '../../cliente/favoritos.service';
import { RecomendacionesService } from '../recomendaciones.service';

@Component({
  selector: 'app-recomendaciones', imports: [TarjetaProducto],
  templateUrl: './recomendaciones.html', styleUrl: './recomendaciones.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Recomendaciones {
  private readonly servicio = inject(RecomendacionesService);
  private readonly auth = inject(AuthService);
  private readonly favoritos = inject(FavoritosService);
  readonly cliente = computed(() => ['CLIENTE', 'PREMIUM'].includes(this.auth.usuario()?.rol ?? ''));
  readonly productos = signal<ProductoCliente[]>([]);
  readonly cargando = signal(true);
  readonly error = signal(false);
  private readonly intento = signal(0);
  constructor() {
    effect((limpiar) => {
      this.intento();
      this.auth.usuario(); // Cambiar de cuenta cancela la respuesta anterior y borra sus resultados.
      const cliente = this.cliente();
      this.productos.set([]);
      this.cargando.set(true);
      this.error.set(false);
      if (cliente) this.favoritos.cargarIds();
      const peticion = this.servicio.obtener(cliente).subscribe({
        next: productos => { this.productos.set(productos); this.cargando.set(false); },
        error: () => { this.error.set(true); this.cargando.set(false); },
      });
      limpiar(() => peticion.unsubscribe());
    });
  }
  reintentar(): void { this.intento.update(i => i + 1); }
}
