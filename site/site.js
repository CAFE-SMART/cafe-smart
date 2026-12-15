const plans = document.querySelectorAll('#planes button')
plans.forEach((plan, index) => {
  plan.addEventListener('click', () => {
    plans.forEach(option => option.setAttribute('aria-pressed', String(option === plan)))
    document.querySelector('[data-id="4240:239"]').textContent = index ? 'Plan Cooperativa' : 'Plan Compraventa'
    document.querySelector('[data-id="4240:240"]').textContent = index
      ? 'Si vendes el café de tus asociados.' : 'Si compras café y lo revendes.'
  })
})

// La descarga siempre sigue la última publicación, incluso sin JavaScript.
async function showRelease() {
  const response = await fetch('https://api.github.com/repos/CAFE-SMART/cafe-smart/releases/latest')
  if (!response.ok) throw new Error('No se pudo consultar la versión')
  const release = await response.json()
  if (!/^v[0-9]+(\.[0-9]+)+$/.test(release.tag_name)) return
  for (const node of document.querySelectorAll('#actual, #version')) {
    node.textContent = release.tag_name.slice(1)
  }
}
showRelease().catch(() => {
  document.querySelector('#actual').textContent = 'más reciente'
  document.querySelector('#version').textContent = ''
})
