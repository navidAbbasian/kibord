export const sourceFor = async () => (await fetch('./words.json')).json()
