#!/usr/bin/env bash
# Decide si hay que publicar un APK nuevo y calcula su versión.
#
# Compara el commit actual con el de la última release. Solo publica si cambió
# algo que forma parte del APK. No modifica archivos del repositorio: la versión
# se entrega a Gradle con -PcafeSmartVersionCode y -PcafeSmartVersionName.
#
# Entradas (variables de entorno):
#   EVENTO       push o workflow_dispatch.
#   INCREMENTO   parche, menor o mayor. Solo cuenta en la ejecución manual.
#   MENSAJE      mensaje del commit. En un push admite [sin-apk],
#                [version:menor] y [version:mayor].
#   CABEZA       commit a evaluar (por defecto HEAD).
#   REPO         owner/repo para consultar la última release con gh.
#   ULTIMA_ETIQUETA, ULTIMO_NOMBRE, ULTIMO_CODIGO
#                datos de la última release. Si faltan, se leen de GitHub.
# Salida: líneas clave=valor en GITHUB_OUTPUT (o en la salida estándar).
set -euo pipefail

# Lo que forma el APK. Pruebas, documentación, página web y workflows no cuentan.
RUTAS_APK=(
  app gradle build.gradle.kts settings.gradle.kts gradle.properties gradlew gradlew.bat
  ':(exclude,glob)app/src/test/**'
  ':(exclude,glob)app/src/androidTest/**'
  ':(exclude,glob)**/*.md'
  ':(exclude)app/google-services.json.example'
)

siguiente_version() { # nombre incremento
  local nombre=$1 incremento=$2
  [[ $nombre =~ ^([0-9]+)\.([0-9]+)(\.([0-9]+))?$ ]] || { echo "Versión no válida: $nombre" >&2; return 1; }
  local mayor=$((10#${BASH_REMATCH[1]})) menor=$((10#${BASH_REMATCH[2]})) parche=$((10#${BASH_REMATCH[4]:-0}))
  case $incremento in
    parche) echo "$mayor.$menor.$((parche + 1))" ;;
    menor) echo "$mayor.$((menor + 1))" ;;
    mayor) echo "$((mayor + 1)).0" ;;
    *) echo "Incremento no válido: $incremento" >&2; return 1 ;;
  esac
}

archivos_apk() { # base cabeza
  git diff --name-only "$1" "$2" -- "${RUTAS_APK[@]}"
}

etiqueta_existe() { # etiqueta
  git rev-parse -q --verify "refs/tags/$1" >/dev/null && return 0
  [[ -n ${REPO:-} ]] && gh api "repos/$REPO/git/ref/tags/$1" >/dev/null 2>&1 && return 0
  return 1
}

salida() {
  if [[ -n ${GITHUB_OUTPUT:-} ]]; then printf '%s=%s\n' "$1" "$2" >> "$GITHUB_OUTPUT"; fi
  printf '%s=%s\n' "$1" "$2"
}

principal() {
  local evento=${EVENTO:-push} cabeza=${CABEZA:-HEAD} mensaje=${MENSAJE:-} incremento=parche
  if [[ $evento == workflow_dispatch ]]; then
    incremento=${INCREMENTO:-parche}
  elif [[ $mensaje == *'[version:mayor]'* ]]; then
    incremento=mayor
  elif [[ $mensaje == *'[version:menor]'* ]]; then
    incremento=menor
  fi

  local etiqueta=${ULTIMA_ETIQUETA:-} nombre=${ULTIMO_NOMBRE:-} codigo=${ULTIMO_CODIGO:-}
  if [[ -z $etiqueta ]]; then
    etiqueta=$(gh api "repos/$REPO/releases/latest" --jq .tag_name)
    local datos
    datos=$(gh release download "$etiqueta" --repo "$REPO" -p version.json -O -)
    nombre=$(jq -er .versionName <<< "$datos")
    codigo=$(jq -er .versionCode <<< "$datos")
  fi
  [[ $etiqueta == "v$nombre" ]] || { echo "La release $etiqueta no coincide con version.json ($nombre)" >&2; return 1; }
  [[ $codigo =~ ^[0-9]+$ ]] || { echo "versionCode no válido: $codigo" >&2; return 1; }

  local base
  base=$(git rev-list -n 1 "refs/tags/$etiqueta" 2>/dev/null) || { echo "No encuentro la etiqueta $etiqueta en el historial" >&2; return 1; }

  local nuevo_nombre nuevo_codigo=$((10#$codigo + 1))
  nuevo_nombre=$(siguiente_version "$nombre" "$incremento")

  local archivos publicar=false motivo
  archivos=$(archivos_apk "$base" "$cabeza")
  if [[ $evento == push && $mensaje == *'[sin-apk]'* ]]; then
    motivo="El commit pide no publicar ([sin-apk])."
  elif [[ -n $archivos ]]; then
    publicar=true
    motivo="Cambios en el APK desde $etiqueta: $(wc -l <<< "$archivos") archivo(s)."
  elif [[ $evento == workflow_dispatch && $incremento != parche ]]; then
    publicar=true
    motivo="Publicación manual de versión $incremento."
  else
    motivo="Sin cambios en el APK desde $etiqueta."
  fi

  if [[ $publicar == true ]] && etiqueta_existe "v$nuevo_nombre"; then
    echo "La etiqueta v$nuevo_nombre ya existe; no se sobrescribe." >&2
    return 1
  fi

  salida publicar "$publicar"
  salida motivo "$motivo"
  salida anterior "$etiqueta"
  salida base "$base"
  salida etiqueta "v$nuevo_nombre"
  salida nombre "$nuevo_nombre"
  salida codigo "$nuevo_codigo"
  if [[ -n $archivos ]]; then
    echo "Archivos del APK que cambiaron:"
    sed 's/^/  /' <<< "$archivos"
  fi
}

if [[ ${BASH_SOURCE[0]} == "$0" ]]; then
  principal
fi
