#!/usr/bin/env bash
# Publica la release ya firmada, solo si el plan sigue siendo válido.
#
# Antes de crear la release vuelve a calcular el plan con los datos actuales
# de GitHub (última release y punta de main). Si algo cambió desde el plan
# (otra release, otra integración, commit antiguo), no publica.
# Si la creación falla a medias, borra el borrador que haya quedado. Nunca
# borra una release publicada.
#
# Entradas: REPO, CABEZA (commit compilado), ETIQUETA, NOMBRE, CODIGO, ANTERIOR,
# y las de planificar.sh (EVENTO, RAMA, ANTES, MENSAJE, INCREMENTO).
# Archivos esperados en el directorio actual: CafeSmart.apk y CafeSmart.apk.sha256.
set -euo pipefail
dir=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)

for v in REPO CABEZA ETIQUETA NOMBRE CODIGO ANTERIOR; do
  [[ -n ${!v:-} ]] || { echo "Falta $v" >&2; exit 1; }
done
[[ -s CafeSmart.apk ]] || { echo "Falta CafeSmart.apk" >&2; exit 1; }
grep -Eqx '[0-9a-f]{64}  CafeSmart\.apk' CafeSmart.apk.sha256 || { echo "CafeSmart.apk.sha256 no tiene el formato esperado" >&2; exit 1; }

# 1. Plan de nuevo, sin datos en caché: lee la release y main en este momento.
plan=$(env -u ULTIMA_ETIQUETA -u ULTIMO_NOMBRE -u ULTIMO_CODIGO -u PUNTA -u GITHUB_OUTPUT \
  bash "$dir/planificar.sh")
valor() { sed -n "s/^$1=//p" <<< "$plan"; }
if [[ $(valor publicar) != true ]]; then
  echo "No se publica: $(valor motivo)"
  exit 0
fi
if [[ $(valor anterior) != "$ANTERIOR" || $(valor etiqueta) != "$ETIQUETA" || $(valor codigo) != "$CODIGO" ]]; then
  echo "El plan cambió durante la compilación ($ANTERIOR → $(valor anterior), $ETIQUETA → $(valor etiqueta)); no se publica." >&2
  exit 1
fi

# 2. Publicar. gh sube los archivos a un borrador y lo publica al final.
limpiar() {
  local borrador
  borrador=$(gh release view "$ETIQUETA" --repo "$REPO" --json isDraft --jq .isDraft 2>/dev/null || echo no)
  if [[ $borrador == true ]]; then
    echo "Borrando el borrador incompleto $ETIQUETA."
    gh release delete "$ETIQUETA" --repo "$REPO" --yes
  fi
}
printf '{"versionCode":%d,"versionName":"%s"}\n' "$CODIGO" "$NOMBRE" > version.json
if ! gh release create "$ETIQUETA" CafeSmart.apk CafeSmart.apk.sha256 version.json --repo "$REPO" \
    --target "$CABEZA" --title "Café Smart $ETIQUETA" --generate-notes --notes-start-tag "$ANTERIOR" --latest; then
  echo "Falló la creación de la release $ETIQUETA." >&2
  limpiar
  exit 1
fi
echo "publicada=$ETIQUETA"
if [[ -n ${GITHUB_OUTPUT:-} ]]; then echo "etiqueta=$ETIQUETA" >> "$GITHUB_OUTPUT"; fi
