#!/usr/bin/env python3
"""Imprime en Markdown la cobertura total de un report.xml de JaCoCo.

Uso: resumen_cobertura.py <report.xml> "<título>" <resultado del paso que lo genera>

Solo lee los contadores del nodo raíz <report>; no promedia ni combina reportes.
Si el archivo no existe:
- y el paso que lo genera falló o se omitió: lo dice y termina sin error (ya falló ese paso);
- y el paso terminó bien (success): termina con error, porque la ruta esperada del reporte
  es incorrecta o AGP no lo generó, y eso no debe pasar desapercibido.
"""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ETIQUETAS = [("LINE", "Líneas"), ("BRANCH", "Ramas"), ("INSTRUCTION", "Instrucciones"), ("METHOD", "Métodos")]


def main() -> int:
    if len(sys.argv) != 4:
        print(__doc__)
        return 2
    ruta, titulo, resultado = Path(sys.argv[1]), sys.argv[2], sys.argv[3]
    print(f"### {titulo}\n")
    if not ruta.is_file():
        if resultado == "success":
            print(f"**Error:** el paso terminó bien pero no existe `{ruta}`. Revisa la ruta del reporte o la configuración de cobertura.\n")
            print(f"Error: falta {ruta} aunque el paso terminó bien", file=sys.stderr)
            return 1
        print(f"No se generó `{ruta}` porque el paso que lo genera no terminó bien (resultado: {resultado}).\n")
        return 0
    raiz = ET.parse(ruta).getroot()
    contadores = {c.get("type"): (int(c.get("missed")), int(c.get("covered"))) for c in raiz.findall("counter")}
    print("| Métrica | Cubiertas | Totales | Cobertura |")
    print("|---|---|---|---|")
    for clave, nombre in ETIQUETAS:
        if clave not in contadores:
            continue
        perdidas, cubiertas = contadores[clave]
        total = perdidas + cubiertas
        porcentaje = f"{100 * cubiertas / total:.2f} %" if total else "n/a"
        print(f"| {nombre} | {cubiertas:,} | {total:,} | {porcentaje} |".replace(",", "."))
    print("\nAlcance: variante debug, todas las clases del módulo `app` (incluye pantallas Compose y código generado). "
          "Es un reporte de un solo tipo de prueba; no se combina con otros.\n")
    return 0


if __name__ == "__main__":
    sys.exit(main())
