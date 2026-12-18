'use strict'

module.exports = (navigation, homeUrl) => {
    if (!homeUrl) return navigation

    return navigation.flatMap((group) => {
        if (!group.root || group.content || !group.items) return [group]

        const items = group.items.filter((item) =>
            item.urlType !== 'internal' || item.url !== homeUrl || item.items?.length
        )
        return items.length ? [{ ...group, items }] : []
    })
}
