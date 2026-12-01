import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { MetodosPago } from './metodos-pago';
import { MetodoPagoService } from '../metodo-pago.service';

const tarjetas = [
  { id: 'tarjeta-a', titular: 'Prueba', ultimosDigitos: '4242', caducidad: '12/99', pendienteRegistro: false },
  { id: 'tarjeta-b', titular: 'Prueba', ultimosDigitos: '4242', caducidad: '12/99', pendienteRegistro: true },
];

describe('HU-18 métodos de pago', () => {
  it('CP-TAR-11 muestra máscara, referencias distintas y aviso de registro pendiente', async () => {
    TestBed.configureTestingModule({ providers: [
      { provide: MetodoPagoService, useValue: { listar: () => of(tarjetas) } },
    ] });
    const fixture = TestBed.createComponent(MetodosPago);
    await fixture.whenStable();
    const texto = fixture.nativeElement.textContent;
    expect(texto.match(/\*\*\*\* \*\*\*\* \*\*\*\* 4242/g)).toHaveLength(2);
    expect(texto).toContain('tarjeta-a');
    expect(texto).toContain('tarjeta-b');
    expect(texto).toContain('Pendiente de volver a registrar');
  });

  it('CP-TAR-12 envía el número solo al alta y limpia número y CVV tras guardar', () => {
    const anadir = vi.fn(() => of(tarjetas[0]));
    TestBed.configureTestingModule({ providers: [
      { provide: MetodoPagoService, useValue: { listar: () => of([]), anadir } },
    ] });
    const componente = TestBed.createComponent(MetodosPago).componentInstance;
    componente.formulario.setValue({ titular: 'Prueba', numeroTarjeta: '4242424242424242', caducidad: '12/99', cvv: '123' });
    componente.guardar();
    expect(anadir).toHaveBeenCalledWith({ titular: 'Prueba', numeroTarjeta: '4242424242424242', caducidad: '12/99', cvv: '123' });
    expect(componente.formulario.controls.numeroTarjeta.value).toBe('');
    expect(componente.formulario.controls.cvv.value).toBe('');
    expect(JSON.stringify(componente.metodos())).not.toContain('4242424242424242');
  });
});
