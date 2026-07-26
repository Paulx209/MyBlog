interface MetaOptions {
  title: string
  description: string
  url?: string
  type?: string
  image?: string | null
}

export function setPageMeta(options: MetaOptions) {
  document.title = options.title
  setNamedMeta('description', options.description)
  setPropertyMeta('og:title', options.title)
  setPropertyMeta('og:description', options.description)
  setPropertyMeta('og:type', options.type || 'website')
  setPropertyMeta('og:url', options.url || window.location.href)
  setNamedMeta('twitter:card', options.image ? 'summary_large_image' : 'summary')
  setNamedMeta('twitter:title', options.title)
  setNamedMeta('twitter:description', options.description)

  if (options.image) {
    const absoluteImage = absoluteUrl(options.image)
    setPropertyMeta('og:image', absoluteImage)
    setNamedMeta('twitter:image', absoluteImage)
  } else {
    removeMeta('property', 'og:image')
    removeMeta('name', 'twitter:image')
  }
}

export function absoluteUrl(value: string) {
  return new URL(value, window.location.origin).toString()
}

function setNamedMeta(name: string, content: string) {
  setMeta('name', name, content)
}

function setPropertyMeta(property: string, content: string) {
  setMeta('property', property, content)
}

function setMeta(attribute: 'name' | 'property', key: string, content: string) {
  let element = document.head.querySelector<HTMLMetaElement>(`meta[${attribute}="${key}"]`)
  if (!element) {
    element = document.createElement('meta')
    element.setAttribute(attribute, key)
    document.head.appendChild(element)
  }
  element.content = content
}

function removeMeta(attribute: 'name' | 'property', key: string) {
  document.head.querySelector<HTMLMetaElement>(`meta[${attribute}="${key}"]`)?.remove()
}
