(() => {
    if (typeof HTMLDialogElement === 'undefined' || !HTMLDialogElement.prototype.showModal) return

    const links = document.querySelectorAll('.doc .image.zoomable > a.image')
    if (!links.length) return

    const dialog = document.createElement('dialog')
    dialog.className = 'image-zoom-dialog'
    const imageContainer = document.createElement('div')
    imageContainer.className = 'image-zoom-content'
    const closeButton = document.createElement('button')
    closeButton.type = 'button'
    closeButton.innerHTML = '<svg width="24" height="24" viewBox="0 0 24 24" fill="none" xmlns="http://www.w3.org/2000/svg" aria-hidden="true"><path d="M6.53033 5.46967C6.23744 5.17678 5.76256 5.17678 5.46967 5.46967C5.17678 5.76256 5.17678 6.23744 5.46967 6.53033L10.9393 12L5.46967 17.4697C5.17678 17.7626 5.17678 18.2374 5.46967 18.5303C5.76256 18.8232 6.23744 18.8232 6.53033 18.5303L12 13.0607L17.4697 18.5303C17.7626 18.8232 18.2374 18.8232 18.5303 18.5303C18.8232 18.2374 18.8232 17.7626 18.5303 17.4697L13.0607 12L18.5303 6.53033C18.8232 6.23744 18.8232 5.76256 18.5303 5.46967C18.2374 5.17678 17.7626 5.17678 17.4697 5.46967L12 10.9393L6.53033 5.46967Z" fill="#202733"/></svg>'
    closeButton.title = 'Lukk'
    closeButton.setAttribute('aria-label', 'Lukk')
    const enlargedImage = document.createElement('img')
    imageContainer.append(closeButton, enlargedImage)
    dialog.append(imageContainer)
    document.body.append(dialog)

    closeButton.addEventListener('click', () => dialog.close())
    dialog.addEventListener('click', (event) => {
        if (event.target !== dialog) return
        const bounds = dialog.getBoundingClientRect()
        if (event.clientX < bounds.left || event.clientX > bounds.right ||
            event.clientY < bounds.top || event.clientY > bounds.bottom) dialog.close()
    })

    links.forEach((link) => {
        const image = link.querySelector('img')
        if (!image) return
        link.classList.add('image-zoom-link')
        link.setAttribute('aria-haspopup', 'dialog')
        link.setAttribute('aria-label', `Forstørr bildet: ${image.alt}`)
        link.addEventListener('click', (event) => {
            if (event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return
            event.preventDefault()
            enlargedImage.src = link.href
            enlargedImage.alt = image.alt
            dialog.setAttribute('aria-label', `Forstørret bilde: ${image.alt}`)
            dialog.showModal()
        })
    })
})()
