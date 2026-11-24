import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { AuthService } from '../../core/auth.service';
import { DireccionService } from '../../direcciones/direccion.service';
import { CarritoService } from '../carrito.service';
import { MetodoPagoService } from '../metodo-pago.service';
import { PagoService } from '../pago.service';
import { Pagar } from './pagar';

/**
 * HU-15 T15.3 (CP-DIR-31 y CP-DIR-32). La dirección escrita a mano al pagar sigue las mismas reglas que la libreta:
 * calle y ciudad no pueden ser solo números, el número solo admite cifras y el error sale junto al campo.
 */
describe('CP-DIR dirección escrita al pagar', () => {
  function crear(): Pagar {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: ActivatedRoute, useValue: { snapshot: { queryParamMap: { get: () => null } } } },
        { provide: CarritoService, useValue: { obtener: () => of({ lineas: [], precioTotal: 0 }) } },
        { provide: MetodoPagoService, useValue: { listar: () => of([]) } },
        { provide: PagoService, useValue: { pagar: vi.fn() } },
        { provide: DireccionService, useValue: { listar: () => of([]), crear: vi.fn() } },
        { provide: AuthService, useValue: { usuario: () => null } },
      ],
    });
    return TestBed.createComponent(Pagar).componentInstance;
  }

  it('CP-DIR-31 calle solo numérica, ciudad solo numérica y número con letras se rechazan con su mensaje', () => {
    const pagar = crear();
    pagar.direccion.setValue({
      calle: '223',
      numero: 'mm',
      pisoPuerta: '',
      ciudad: '232333',
      codigoPostal: '13001',
      destinatario: '',
      provincia: '',
    });
    pagar.direccion.markAllAsTouched();
    expect(pagar.direccion.invalid).toBe(true);
    expect(pagar.mensaje('calle')).toBe('La calle no puede ser solo números: añade el nombre de la vía.');
    expect(pagar.mensaje('numero')).toBe('El número solo puede contener cifras (hasta 5).');
    expect(pagar.mensaje('ciudad')).toBe('La ciudad no puede ser solo números ni símbolos.');
  });

  it('CP-DIR-32 una dirección válida no da errores y al guardarla se exigen destinatario y provincia válidos', () => {
    const pagar = crear();
    pagar.direccion.setValue({
      calle: 'Calle Mayor',
      numero: '5',
      pisoPuerta: '2ºB',
      ciudad: 'Ciudad Real',
      codigoPostal: '13001',
      destinatario: '',
      provincia: '',
    });
    pagar.direccion.markAllAsTouched();
    expect(pagar.direccion.valid).toBe(true);
    pagar.cambiarGuardarDireccion(true);
    pagar.direccion.patchValue({ destinatario: 'Ana 2', provincia: '<b>' });
    pagar.direccion.markAllAsTouched();
    expect(pagar.mensaje('destinatario')).toContain('sin números');
    expect(pagar.mensaje('provincia')).toContain('La provincia solo puede llevar letras');
  });
});
