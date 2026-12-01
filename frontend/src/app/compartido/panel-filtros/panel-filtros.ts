import { Component, input, output } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { Categoria } from '../../admin/categoria.service';
import { FiltrosCatalogo, VALORACIONES } from '../../cliente/catalogo.service';

export interface CambioPrecio {
  campo: 'precioMinimo' | 'precioMaximo';
  evento: Event;
}

/**
 * HU-20: navegación por categorías y filtros por precio, valoración y disponibilidad, compartidos por el catálogo de los
 * clientes y el de administración. Solo pinta y avisa de lo que se pulsa: cada pantalla aplica los filtros.
 * Tests: catalogo.spec.ts.
 */
@Component({
  selector: 'app-panel-filtros',
  imports: [FormsModule],
  templateUrl: './panel-filtros.html',
  styleUrl: './panel-filtros.css',
})
export class PanelFiltros {
  readonly categorias = input.required<Categoria[]>();
  readonly categoriasVisibles = input.required<Categoria[]>();
  readonly categoriasDesplegable = input.required<Categoria[]>();
  readonly filtros = input.required<FiltrosCatalogo>();
  readonly hayFiltros = input.required<boolean>();

  readonly categoriaPulsada = output<string>();
  readonly desplegableCambiado = output<Event>();
  readonly precioEscrito = output<CambioPrecio>();
  readonly precioConfirmado = output<CambioPrecio>();
  readonly valoracionElegida = output<string>();
  readonly disponiblesCambiado = output<boolean>();
  readonly filtrosLimpiados = output<void>();

  protected readonly valoraciones = VALORACIONES;
}
