import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-selector-estadisticas',
  imports: [RouterLink],
  templateUrl: './selector-estadisticas.html',
  styleUrls: ['../../admin/admin-shared.css', '../vendedor-shared.css', './selector-estadisticas.css'],
})
export class SelectorEstadisticas {}
