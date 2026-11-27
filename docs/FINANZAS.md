# Reglas financieras

Las seis monedas admitidas usan dos decimales en la aplicación. Un importe de 25,50 se guarda como 2550 en un Long. El formulario admite coma o punto decimal. Para evitar cobros distintos al importe introducido, se exige un máximo de dos decimales. Un precio o movimiento debe ser positivo. Un costo puede ser cero si se conoce. El costo vacío se conserva como null.

| Indicador | Cálculo en el periodo seleccionado |
|---|---|
| Ingresos por ventas | Suma de ventas registradas y vigentes |
| Ingresos totales | Ventas + ingresos adicionales |
| Egresos | Suma de todos los movimientos de salida |
| Balance de efectivo | Ingresos totales − egresos |
| Costo vendido | Suma del costo histórico unitario × cantidad |
| Utilidad bruta | Ventas − costo vendido |
| Margen bruto | 100 × utilidad bruta / ventas |
| Utilidad operativa estimada | Utilidad bruta + ingresos adicionales − gastos operativos |
| ROI estimado | 100 × utilidad operativa estimada / inversión en equipo o activos |

Los porcentajes usan BigDecimal y redondeo HALF_UP a dos decimales. Un denominador cero muestra «Sin base de cálculo». Una venta vigente con costo desconocido deja la utilidad bruta, el margen, la utilidad operativa y el ROI pendientes por información incompleta. Un periodo sin ventas tiene costo vendido cero. Las pérdidas y los balances negativos se conservan.

| Categoría de egreso | Caja | Tratamiento para los indicadores |
|---|---|---|
| Insumos, empaque | Salida | El costo consumido se reconoce mediante las partidas vendidas |
| Operación, servicios, transporte | Salida | Reduce la utilidad operativa estimada |
| Equipo, inversión | Salida | Aumenta la base del ROI |
| Otros | Salida | Permanece sin imputación a costos operativos |

Al registrar un gasto operativo, usa importes que no estén ya incluidos en el costo unitario. El balance refleja entradas y salidas de efectivo. Los indicadores de rentabilidad son estimaciones que dependen de la clasificación, los costos y los movimientos registrados.

Los periodos se delimitan por fechas del calendario local con inicio inclusivo y fin exclusivo. «Últimos 7 días» incluye hoy y los seis días anteriores. El gráfico de seis días tiene una ventana fija e independiente. Las ventas anuladas permanecen consultables y quedan excluidas de todos los cálculos. La aplicación mantiene una sola moneda por negocio con importes registrados.
