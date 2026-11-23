import { TestBed } from '@angular/core/testing';
import { provideRouter, ActivatedRoute } from '@angular/router';
import { of } from 'rxjs';
import { Pagar } from './pagar';
import { CarritoService } from '../carrito.service';
import { MetodoPagoService } from '../metodo-pago.service';
import { PagoService } from '../pago.service';
import { DireccionService } from '../../direcciones/direccion.service';
import { AuthService } from '../../core/auth.service';

const heredada = { id: 'antigua', titular: 'Prueba', ultimosDigitos: '4242', caducidad: '12/99', pendienteRegistro: true };

describe('HU-18 checkout', () => {
  it('CP-TAR-13 no preselecciona ni permite elegir una tarjeta pendiente', () => {
    TestBed.configureTestingModule({ providers: [
      provideRouter([]),
      { provide: ActivatedRoute, useValue: { snapshot: { queryParamMap: { get: () => null } } } },
      { provide: CarritoService, useValue: { obtener: () => of({ lineas: [], precioTotal: 0 }) } },
      { provide: MetodoPagoService, useValue: { listar: () => of([heredada]) } },
      { provide: PagoService, useValue: { pagar: vi.fn() } },
      { provide: DireccionService, useValue: { listar: () => of([]) } },
      { provide: AuthService, useValue: { usuario: () => null } },
    ] });
    const componente = TestBed.createComponent(Pagar).componentInstance;
    componente.ngOnInit();
    expect(componente.tarjetaElegida()).toBeNull();
    componente.elegirTarjeta('antigua');
    expect(componente.tarjetaElegida()).toBeNull();
    componente.tarjetas.set([heredada, { ...heredada, id: 'nueva', pendienteRegistro: false }]);
    componente.elegirTarjeta('nueva');
    expect(componente.tarjetaElegida()).toBe('nueva');
  });
});
