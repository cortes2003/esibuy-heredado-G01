import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { MetodosPago } from './metodos-pago';
import { MetodoPagoService } from '../metodo-pago.service';

describe('HU-17 altas simuladas', () => {
  for (const [tipo, dato, campo] of [['PAYPAL', 'prueba@example.test', 'correo'], ['BIZUM', '+34 612 345 678', 'telefono']]) {
    it(`CP-PAG registra ${tipo} sin enviar campos de tarjeta`, async () => {
      const anadir = vi.fn(() => of({ id: 'nuevo', tipo, descripcion: 'Enmascarado', pendienteRegistro: false }));
      TestBed.configureTestingModule({ providers: [{ provide: MetodoPagoService, useValue: { listar: () => of([]), anadir } }] });
      const fixture = TestBed.createComponent(MetodosPago);
      const componente = fixture.componentInstance;
      componente.abrirFormulario();
      componente.cambiarTipo(tipo);
      componente.contacto.setValue(dato);
      await fixture.whenStable();
      expect(fixture.nativeElement.querySelector('input[type=' + (tipo === 'PAYPAL' ? 'email' : 'tel') + ']')).toBeTruthy();
      componente.guardar();
      expect(anadir).toHaveBeenCalledWith({ tipo, [campo]: dato.replace(/ /g, '') });
      expect(componente.contacto.value).toBe('');
    });
  }
  it('CP-PAG no envía contactos inválidos', () => {
    const anadir = vi.fn();
    TestBed.configureTestingModule({ providers: [{ provide: MetodoPagoService, useValue: { anadir } }] });
    const componente = TestBed.createComponent(MetodosPago).componentInstance;
    for (const tipo of ['PAYPAL', 'BIZUM']) {
      componente.cambiarTipo(tipo);
      componente.contacto.setValue('invalido');
      componente.guardar();
    }
    expect(anadir).not.toHaveBeenCalled();
  });
});
