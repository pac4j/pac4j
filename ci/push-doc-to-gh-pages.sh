#!/bin/bash

set -euo pipefail

echo -e "Starting with project documentation...\n"

echo -e "Copying project documentation over to $HOME/docs-latest...\n"
cp -R documentation "$HOME/docs-latest"

echo -e "Finished with project documentation...\n"

cd "$HOME"
git config --global user.email "actions@github.com"
git config --global user.name "Github Actions"
echo -e "Cloning the gh-pages branch...\n"
git clone --depth 1 --quiet --branch=gh-pages "https://${GH_TOKEN}@github.com/pac4j/pac4j" gh-pages > /dev/null

cd gh-pages

echo -e "Starting to move project documentation over...\n"

export BRANCH=${GITHUB_REF#"refs/heads/"}
echo -e "BRANCH: $BRANCH"

if [ "$GITHUB_REF" == "refs/heads/master" ]; then

    echo -e "Removing previous documentation from the root...\n"
    # cp -Rf never deletes, so files renamed or removed in master would otherwise
    # linger here forever. Only prune the directories that documentation/ fully
    # owns: others/, CNAME and the per-version directories must survive.
    # gettingstarted.html and implementations.html are leftovers from before those
    # pages became Markdown: they build to the same URL as the .md and shadow it.
    # The root how-to-secure-a-*.md files are leftovers from before the guides moved
    # to howto/: their permalinks keep the same URLs, so both copies would collide.
    git rm -rq --ignore-unmatch blog docs howto css fonts img js _layouts _includes _data \
        gettingstarted.html implementations.html 'how-to-secure-a-*.md'

    echo -e "Copying new docs from $HOME/docs-latest over to gh-pages...\n"
    cp -Rf "$HOME/docs-latest/"* .
    echo -e "Copied project documentation...\n"

else

    echo -e "Removing previous documentation from $BRANCH...\n"
    git rm -rf --ignore-unmatch ./"$BRANCH" > /dev/null

    echo -e "Creating $BRANCH directory...\n"
    test -d "./$BRANCH" || mkdir -m777 -v "./$BRANCH"

    echo -e "Copying new docs from $HOME/docs-latest over to $BRANCH...\n"
    cp -Rf "$HOME/docs-latest/"* "./$BRANCH"
    echo -e "Copied project documentation...\n"

fi

echo -e "Removing absolute permalinks from the archived versions...\n"
# An archived copy keeps the front matter of its branch: with "permalink: /how-to-....html"
# or "/404.html" it builds to the URL of the current page, which then appears several
# times in sitemap.xml and may be served from an old version. Without it, the copy
# builds under its version directory.
{ grep -rl --null '^permalink: /' --include='*.md' ./*.x || true; } | xargs -0 -r sed -i '/^permalink: \//d'

echo -e "Adding changes to the git index...\n"
git add -f . > /dev/null

staged_changes=$(git diff --cached --name-only)
if [ -z "$staged_changes" ]; then
    echo -e "No documentation changes to publish.\n"
    exit 0
fi

echo -e "Committing changes...\n"
git commit -m "Published doc from $BRANCH to [gh-pages]. Build ${GITHUB_RUN_ID}-${GITHUB_RUN_NUMBER} " > /dev/null

echo -e "Pushing upstream to origin...\n"
git push -fq origin gh-pages > /dev/null

echo -e "Successfully published documentation to [gh-pages] branch.\n"
