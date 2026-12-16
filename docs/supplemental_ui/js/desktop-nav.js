;(() => {
    const sidebar = document.querySelector('.nav-container')
    if (!sidebar) return

    const desktop = window.matchMedia('(min-width: 1024px)')
    const toggle = sidebar.querySelector('.nav-collapse')
    const panels = sidebar.querySelector('.panels')
    const mobileToggle = document.querySelector('.toolbar > .nav-toggle')
    const menu = sidebar.querySelector('.nav-menu')
    const treeToggle = menu?.querySelector('.nav-menu-toggle')
    const actions = sidebar.querySelector('.nav-actions')
    const storageKey = 'pensjonsbrev.nav.collapsed'
    let collapsed = window.sessionStorage.getItem(storageKey) === 'true'

    function updateSidebar() {
        const isDesktop = desktop.matches
        if (isDesktop) {
            if (mobileToggle?.classList.contains('is-active')) mobileToggle.click()
            sidebar.querySelector('.nav').style.removeProperty('height')
        }

        const hidePanels = isDesktop && collapsed
        toggle.hidden = !isDesktop
        if (hidePanels && panels.contains(document.activeElement)) toggle.focus()
        panels.hidden = hidePanels
        panels.inert = hidePanels
        document.body.classList.toggle('nav-collapsed', hidePanels)
        const label = hidePanels ? 'Vis venstremeny' : 'Skjul venstremeny'
        toggle.setAttribute('aria-expanded', String(!hidePanels))
        toggle.setAttribute('aria-label', label)
        toggle.title = label

        // The bundle has already wired this button and decides whether it applies.
        if (treeToggle && treeToggle.style.display !== 'none') {
            const hadFocus = document.activeElement === treeToggle
            if (isDesktop) actions.append(treeToggle)
            else menu.prepend(treeToggle)
            actions.hidden = !isDesktop
            if (hadFocus) treeToggle.focus()
        }
    }

    toggle.addEventListener('click', () => {
        collapsed = !collapsed
        updateSidebar()
        window.sessionStorage.setItem(storageKey, String(collapsed))
    })
    desktop.addEventListener('change', updateSidebar)
    updateSidebar()

    if (treeToggle) {
        treeToggle.addEventListener('click', () => {
            const label = treeToggle.classList.contains('is-active') ? 'Trekk sammen alle' : 'Utvid alle'
            treeToggle.setAttribute('aria-label', label)
            treeToggle.title = label
        })
    }

    function syncExpanded(button, panel) {
        function update() {
            button.setAttribute('aria-expanded', String(panel.classList.contains('is-active')))
        }
        new MutationObserver(update).observe(panel, { attributes: true, attributeFilter: ['class'] })
        update()
    }

    if (mobileToggle) syncExpanded(mobileToggle, mobileToggle)
    const topbarToggle = document.querySelector('.navbar-burger')
    if (topbarToggle) syncExpanded(topbarToggle, topbarToggle)

    for (const button of panels.querySelectorAll('.nav-item-toggle')) {
        const label = button.nextElementSibling.textContent.trim()
        button.setAttribute('aria-label', `Undersider for ${label}`)
        syncExpanded(button, button.parentElement)
    }
})()
